package com.example.demo.admincontrollers;

import com.example.demo.entity.User;
import com.example.demo.adminservices.AdminUserService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping({"/admin/user", "/api/admin/user"})
public class AdminUserController {
    private final AdminUserService adminUserService;
    public AdminUserController(AdminUserService adminUserService) { this.adminUserService = adminUserService; }

    @PutMapping("/modify")
    public ResponseEntity<?> modifyUser(@RequestBody Map<String, Object> body) {
        try {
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

    private Map<String, Object> safeUser(User user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", user.getUserId());
        result.put("username", user.getUsername());
        result.put("email", user.getEmail());
        result.put("role", user.getRole().name());
        result.put("createdAt", user.getCreatedAt());
        result.put("updatedAt", user.getUpdatedAt());
        return result;
    }
}
