// Admin Service for Modify User functionality
package com.example.demo.adminservices;
import com.example.demo.entity.User;
import com.example.demo.entity.Role;
import com.example.demo.repository.JWTTokenRepository;
import com.example.demo.repository.UserRepository;

import jakarta.transaction.Transactional;

import org.springframework.stereotype.Service;
import java.util.Optional;
import java.util.List;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Service
public class AdminUserService {
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();
	 private final UserRepository userRepository;
	    private final JWTTokenRepository jwtTokenRepository;

	    public AdminUserService(UserRepository userRepository, JWTTokenRepository jwtTokenRepository) {
	        this.userRepository = userRepository;
	        this.jwtTokenRepository = jwtTokenRepository;
	    }
	    
	    
	    @Transactional
	    public User modifyUser(Integer userId, String username, String email, String role) {
	    	 // Check if the user exists
	        Optional<User> userOptional = userRepository.findById(userId);
	        if (userOptional.isEmpty()) {
	            throw new IllegalArgumentException("User not found");
	        }
	        User existingUser = userOptional.get();
	        // Update user fields
	        if (username != null && !username.isEmpty()) {
	            existingUser.setUsername(username);
	        }
	        if (email != null && !email.isEmpty()) {
	            existingUser.setEmail(email);
	        }
	        if (role != null && !role.isEmpty()) {
                try {
                    Role requestedRole = Role.valueOf(role);
                    if (existingUser.getRole() == Role.ADMIN && requestedRole != Role.ADMIN) {
                        long adminCount = userRepository.findAll().stream()
                                .filter(user -> user.getRole() == Role.ADMIN).count();
                        if (adminCount <= 1) {
                            throw new IllegalArgumentException("The last administrator role cannot be removed");
                        }
                    }
                    existingUser.setRole(requestedRole);
                } catch (IllegalArgumentException e) {
                    if (e.getMessage() != null && e.getMessage().startsWith("The last administrator")) throw e;
                    throw new IllegalArgumentException("Invalid role: " + role);
                }
            }

	        // Delete associated JWT tokens
	        jwtTokenRepository.deleteByUserId(userId);

	        // Save updated user
	        return userRepository.save(existingUser);
    }

    @Transactional
    public User createUser(String username, String email, String rawPassword, String role) {
        if (username == null || username.isBlank()) throw new IllegalArgumentException("Username is required");
        if (email == null || email.isBlank()) throw new IllegalArgumentException("Email is required");
        if (rawPassword == null || rawPassword.length() < 8) throw new IllegalArgumentException("Password must contain at least 8 characters");
        if (userRepository.findByUsername(username.trim()).isPresent()) throw new IllegalArgumentException("Username is already in use");
        if (userRepository.findByEmail(email.trim()).isPresent()) throw new IllegalArgumentException("Email is already in use");

        Role assignedRole;
        try { assignedRole = role == null || role.isBlank() ? Role.CUSTOMER : Role.valueOf(role); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("Invalid role"); }

        User user = new User();
        user.setUsername(username.trim());
        user.setEmail(email.trim());
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(assignedRole);
        user.setCreatedAt(java.time.LocalDateTime.now());
        user.setUpdatedAt(java.time.LocalDateTime.now());
        return userRepository.save(user);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Transactional
    public void deleteUser(Integer userId, Integer requestingAdminId) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (target.getUserId().equals(requestingAdminId)) {
            throw new IllegalArgumentException("You cannot delete your own administrator account");
        }
        if (target.getRole() == Role.ADMIN) {
            long adminCount = userRepository.findAll().stream()
                    .filter(user -> user.getRole() == Role.ADMIN).count();
            if (adminCount <= 1) {
                throw new IllegalArgumentException("The last administrator account cannot be deleted");
            }
        }
        jwtTokenRepository.deleteByUserId(userId);
        userRepository.delete(target);
    }

    public User getUserById(Integer userId) {
        return userRepository.findById(userId).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }
}
