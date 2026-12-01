package com.example.demo.service;

import com.example.demo.entity.CartItem;
import com.example.demo.entity.Order;
import com.example.demo.entity.OrderItem;
import com.example.demo.entity.OrderStatus;
import com.example.demo.repository.CartRepository;
import com.example.demo.repository.OrderItemRepository;
import com.example.demo.repository.OrderRepository;
import com.razorpay.RazorpayClient;
import com.razorpay.RazorpayException;
import org.json.JSONObject;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class PaymentService {
    @Value("${razorpay.key_id}") private String razorpayKeyId;
    @Value("${razorpay.key_secret}") private String razorpayKeySecret;
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final CartRepository cartRepository;

    public PaymentService(OrderRepository orderRepository, OrderItemRepository orderItemRepository, CartRepository cartRepository) {
        this.orderRepository = orderRepository;
        this.orderItemRepository = orderItemRepository;
        this.cartRepository = cartRepository;
    }

    @Transactional
    public String createOrder(int userId, BigDecimal clientAmount, Map<String, String> shipping, String paymentChoice, String couponCode) throws RazorpayException {
        List<CartItem> cartItems = cartRepository.findCartItemsWithProductDetails(userId);
        if (cartItems.isEmpty()) throw new IllegalArgumentException("Your cart is empty. Add products before checkout.");
        validateShipping(shipping);

        // Never trust the browser's subtotal. Recalculate it from current database prices and cart quantities.
        BigDecimal subtotal = cartItems.stream()
                .map(item -> item.getProduct().getPrice().multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);
        BigDecimal shippingFee = subtotal.compareTo(BigDecimal.ZERO) > 0 && subtotal.compareTo(new BigDecimal("999")) < 0
                ? new BigDecimal("99.00") : BigDecimal.ZERO;
        BigDecimal tax = subtotal.multiply(new BigDecimal("0.10")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal discount = BigDecimal.ZERO;
        if ("SAVVY10".equalsIgnoreCase(couponCode)) {
            discount = subtotal.multiply(new BigDecimal("0.10")).setScale(0, RoundingMode.HALF_UP);
        } else if ("WELCOME50".equalsIgnoreCase(couponCode)) {
            discount = subtotal.min(new BigDecimal("50.00"));
        } else if (couponCode != null && !couponCode.isBlank()) {
            throw new IllegalArgumentException("Coupon is invalid or expired");
        }
        BigDecimal serverTotal = subtotal.add(shippingFee).add(tax).subtract(discount).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
        if (clientAmount == null || clientAmount.compareTo(serverTotal) != 0)
            throw new IllegalArgumentException("Cart total changed. Refresh your cart and try again.");
        if (serverTotal.compareTo(BigDecimal.ZERO) <= 0)
            throw new IllegalArgumentException("Order total must be greater than zero");

        int amountPaise = serverTotal.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.UNNECESSARY).intValueExact();
        RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
        JSONObject request = new JSONObject();
        request.put("amount", amountPaise);
        request.put("currency", "INR");
        request.put("receipt", "ss_" + java.util.UUID.randomUUID());
        com.razorpay.Order razorpayOrder = client.orders.create(request);
        String orderId = razorpayOrder.get("id");

        Order order = new Order();
        order.setOrderId(orderId);
        order.setUserId(userId);
        order.setTotalAmount(serverTotal);
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentMethod(normalizePaymentChoice(paymentChoice));
        order.setShippingName(shipping.get("fullName"));
        order.setShippingPhone(shipping.get("phone"));
        order.setShippingEmail(shipping.get("email"));
        order.setShippingAddress(shipping.get("address"));
        order.setShippingCity(shipping.get("city"));
        order.setShippingState(shipping.get("state"));
        order.setShippingPincode(shipping.get("pincode"));
        order.setCreatedAt(LocalDateTime.now());
        order.setUpdatedAt(LocalDateTime.now());
        orderRepository.save(order);

        for (CartItem item : cartItems) {
            OrderItem orderItem = new OrderItem();
            BigDecimal price = item.getProduct().getPrice();
            orderItem.setOrder(order);
            orderItem.setProductId(item.getProduct().getProductId());
            orderItem.setQuantity(item.getQuantity());
            orderItem.setPricePerUnit(price);
            orderItem.setTotalPrice(price.multiply(BigDecimal.valueOf(item.getQuantity())).setScale(2, RoundingMode.HALF_UP));
            orderItemRepository.save(orderItem);
        }
        return orderId;
    }

    @Transactional
    public boolean verifyPayment(String orderId, String paymentId, String signature, int userId) {
        try {
            if (isBlank(orderId) || isBlank(paymentId) || isBlank(signature)) return false;
            Order order = orderRepository.findById(orderId).orElse(null);
            if (order == null || order.getUserId() != userId) return false;
            if (order.getStatus() == OrderStatus.SUCCESS) return true;
            if (order.getStatus() != OrderStatus.PENDING) return false;
            JSONObject attributes = new JSONObject();
            attributes.put("razorpay_order_id", orderId);
            attributes.put("razorpay_payment_id", paymentId);
            attributes.put("razorpay_signature", signature);
            if (!com.razorpay.Utils.verifyPaymentSignature(attributes, razorpayKeySecret)) return false;

            RazorpayClient client = new RazorpayClient(razorpayKeyId, razorpayKeySecret);
            com.razorpay.Payment payment = client.payments.fetch(paymentId);
            if (!orderId.equals(payment.get("order_id"))) return false;
            String status = payment.get("status");
            if (!"captured".equalsIgnoreCase(status)) return false;
            Object amountValue = payment.get("amount");
            if (amountValue == null || new BigDecimal(amountValue.toString()).compareTo(
                    order.getTotalAmount().multiply(BigDecimal.valueOf(100))) != 0) return false;
            String method = payment.get("method");
            if (!isBlank(method)) order.setPaymentMethod("RAZORPAY_" + method.toUpperCase());
            order.setStatus(OrderStatus.SUCCESS);
            order.setUpdatedAt(LocalDateTime.now());
            orderRepository.save(order);
            cartRepository.deleteAllCartItemsByUserId(userId);
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void validateShipping(Map<String, String> shipping) {
        String[] required = {"fullName", "phone", "email", "address", "city", "state", "pincode"};
        for (String field : required) if (shipping.get(field) == null || shipping.get(field).trim().isEmpty())
            throw new IllegalArgumentException("Delivery field is required: " + field);
        if (!shipping.get("phone").matches("[0-9+() -]{10,16}")) throw new IllegalArgumentException("Enter a valid phone number");
        if (!shipping.get("pincode").matches("[0-9]{6}")) throw new IllegalArgumentException("Enter a valid 6-digit PIN code");
    }
    private String normalizePaymentChoice(String choice) {
        if (choice == null || choice.isBlank()) return "RAZORPAY";
        String value = choice.trim().toUpperCase();
        if (value.equals("UPI")) return "RAZORPAY_UPI";
        if (value.equals("CARD")) return "RAZORPAY_CARD";
        return "RAZORPAY";
    }
    private boolean isBlank(String value) { return value == null || value.isBlank(); }
}
