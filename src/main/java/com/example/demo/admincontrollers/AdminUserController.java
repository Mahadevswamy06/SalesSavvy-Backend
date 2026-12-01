package com.example.demo.admincontrollers;

import com.example.demo.entity.User;
import com.example.demo.entity.Role;
import com.example.demo.adminservices.AdminUserService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/admin/user", "/api/admin/user"})
public class AdminUserController {
    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @PostMapping("/create")
    public ResponseEntity<?> createUser(@RequestBody Map<String, Object> body) {
        try {
            User created = adminUserService.createUser(
                    (String) body.get("username"),
                    (String) body.get("email"),
                    (String) body.get("password"),
                    (String) body.get("role"));
            return ResponseEntity.status(HttpStatus.CREATED).body(safeUser(created));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        }
    }

    @GetMapping("/all")
    public ResponseEntity<List<Map<String, Object>>> getAllUsers() {
        return ResponseEntity.ok(adminUserService.getAllUsers().stream().map(this::safeUser).toList());
    }

    @PutMapping("/modify")
    public ResponseEntity<?> modifyUser(@RequestBody Map<String, Object> body) {
        try {
            if (body.get("userId") == null) return ResponseEntity.badRequest().body(Map.of("error", "User ID is required"));
            Integer id = Integer.valueOf(body.get("userId").toString());
            User user = adminUserService.modifyUser(id, (String) body.get("username"),
                    (String) body.get("email"), (String) body.get("role"));
            return ResponseEntity.ok(safeUser(user));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("error", "Unable to update user"));
        }
    }

    @GetMapping("/getbyid")
    public ResponseEntity<?> getUserById(@RequestParam Integer userId) {
        try { return ResponseEntity.ok(safeUser(adminUserService.getUserById(userId))); }
        catch (IllegalArgumentException e) { return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("error", e.getMessage())); }
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<?> deleteUser(@PathVariable Integer userId, HttpServletRequest request) {
        Object authenticated = request.getAttribute("authenticatedUser");
        if (!(authenticated instanceof User admin) || admin.getRole() != Role.ADMIN) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("error", "Administrator access required"));
        }
        try {
            adminUserService.deleteUser(userId, admin.getUserId());
            return ResponseEntity.ok(Map.of("message", "User deleted successfully"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("error", "This user has related records and cannot be deleted."));
        }
    }

    private Map<String, Object> safeUser(User user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", user.getUserId());
        result.put("username", user.getUsername());
        result.put("email", user.getEmail());
        result.put("role", user.getRole().name());
        result.put("phone", user.getPhone());
        result.put("createdAt", user.getCreatedAt());
        result.put("updatedAt", user.getUpdatedAt());
        return result;
    }
}
