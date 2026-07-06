package com.zidio.nexushr.auth;

import com.zidio.nexushr.audit.AuditService;
import com.zidio.nexushr.common.BadRequestException;
import com.zidio.nexushr.employee.Employee;
import com.zidio.nexushr.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final AuthenticationManager authenticationManager;
    private final EmployeeRepository employeeRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    @Value("${app.jwt.refresh-token-days}")
    private long refreshTokenDays;

    @Transactional
    public AuthDtos.AuthResponse login(AuthDtos.LoginRequest request) {
        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email(), request.password()));
        Employee employee = employeeRepository.findByEmail(request.email())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        auditService.log(employee, "LOGIN", "Employee logged in");
        return buildAuthResponse(employee);
    }

    @Transactional
    public AuthDtos.AuthResponse refresh(AuthDtos.RefreshRequest request) {
        RefreshToken stored = refreshTokenRepository.findByToken(request.refreshToken())
                .orElseThrow(() -> new BadRequestException("Invalid refresh token"));
        if (!stored.isActive()) {
            throw new BadRequestException("Refresh token expired or revoked. Please log in again.");
        }
        // Rotate: revoke the used token and issue a new one
        stored.setRevoked(true);
        refreshTokenRepository.save(stored);
        return buildAuthResponse(stored.getEmployee());
    }

    @Transactional
    public void logout(Employee employee) {
        refreshTokenRepository.revokeAllForEmployee(employee.getId());
        auditService.log(employee, "LOGOUT", "Employee logged out");
    }

    @Transactional
    public void changePassword(Employee employee, AuthDtos.ChangePasswordRequest request) {
        if (!passwordEncoder.matches(request.currentPassword(), employee.getPassword())) {
            throw new BadRequestException("Current password is incorrect");
        }
        employee.setPassword(passwordEncoder.encode(request.newPassword()));
        employeeRepository.save(employee);
        refreshTokenRepository.revokeAllForEmployee(employee.getId());
        auditService.log(employee, "PASSWORD_CHANGE", "Password changed");
    }

    private AuthDtos.AuthResponse buildAuthResponse(Employee employee) {
        String accessToken = jwtService.generateAccessToken(employee);

        RefreshToken refreshToken = new RefreshToken();
        refreshToken.setToken(UUID.randomUUID().toString());
        refreshToken.setEmployee(employee);
        refreshToken.setExpiresAt(Instant.now().plus(Duration.ofDays(refreshTokenDays)));
        refreshTokenRepository.save(refreshToken);

        return new AuthDtos.AuthResponse(accessToken, refreshToken.getToken(), toUserInfo(employee));
    }

    @Transactional(readOnly = true)
    public AuthDtos.UserInfo getUserInfo(Long employeeId) {
        return toUserInfo(employeeRepository.findById(employeeId)
                .orElseThrow(() -> new BadRequestException("Employee not found")));
    }

    public AuthDtos.UserInfo toUserInfo(Employee e) {
        return new AuthDtos.UserInfo(
                e.getId(), e.getEmployeeCode(), e.getFullName(), e.getEmail(),
                e.getRole().name(), e.getDesignation(),
                e.getDepartment() != null ? e.getDepartment().getName() : null);
    }
}
