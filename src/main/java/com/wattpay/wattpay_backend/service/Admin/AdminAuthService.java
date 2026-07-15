package com.wattpay.wattpay_backend.service.Admin;


import com.wattpay.wattpay_backend.dto.*;
import com.wattpay.wattpay_backend.dto.responses.AdminLoginResponse;
import com.wattpay.wattpay_backend.dto.responses.AdminUserDto;
import com.wattpay.wattpay_backend.model.Role;
import com.wattpay.wattpay_backend.model.User;
import com.wattpay.wattpay_backend.security.JwtUtil;
import com.wattpay.wattpay_backend.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.*;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private final AuthenticationManager authManager;
    private final UserRepository userRepo;
    private final JwtUtil jwtUtil;

    public AdminLoginResponse login(AuthRequest req) {

        // 1. Authenticate credentials
        authManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                        req.getEmail(),
                        req.getPassword()
                )
        );

        // 2. Fetch user
        User user = userRepo.findByEmail(req.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        // 3. Ensure NOT ROLE_USER (role_id != 1)
        boolean isAdmin = user.getRoles().stream()
                .anyMatch(role -> role.getId() != 1);

        if (!isAdmin) {
            throw new BadCredentialsException("Unauthorized: Admin access only");
        }

        // 4. Generate service token
        String serviceToken = jwtUtil.generateToken(user.getEmail());

        return new AdminLoginResponse(
                serviceToken,
                new AdminUserDto(
                        user.getId().toString(),
                        user.getEmail(),
                        user.getFullName(),
                        displayRole(user)
                )
        );
    }

    private String displayRole(User user) {
        return user.getRoles().stream()
                .map(Role::getName)
                .filter(role -> !"ROLE_USER".equals(role))
                .findFirst()
                .map(role -> role.replace("ROLE_", ""))
                .orElse("ADMIN");
    }
}
