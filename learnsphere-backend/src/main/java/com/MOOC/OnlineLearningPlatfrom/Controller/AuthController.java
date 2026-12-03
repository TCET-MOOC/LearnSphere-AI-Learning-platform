package com.MOOC.OnlineLearningPlatfrom.Controller;

import com.MOOC.OnlineLearningPlatfrom.Dto.AuthDtos.*;
import com.MOOC.OnlineLearningPlatfrom.Dto.UserResponseDto;
import com.MOOC.OnlineLearningPlatfrom.Service.AuthService;
import com.MOOC.OnlineLearningPlatfrom.Service.RefreshTokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import com.MOOC.OnlineLearningPlatfrom.Security.CustomUserDetails;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final RefreshTokenService refreshTokenService;
    private final boolean exposeResetToken;

    public AuthController(AuthService authService, RefreshTokenService refreshTokenService,
                          @org.springframework.beans.factory.annotation.Value("${app.auth.expose-reset-token:false}") boolean exposeResetToken) {
        this.authService = authService;
        this.refreshTokenService = refreshTokenService;
        this.exposeResetToken = exposeResetToken;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
                                                 HttpServletRequest httpRequest) {
        AuthResponse response = authService.register(request);
        ResponseCookie cookie = refreshTokenService.buildRefreshCookie(response.getRefreshToken(),
                httpRequest != null && httpRequest.isSecure());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request,
                                              HttpServletRequest httpRequest) {
        AuthResponse response = authService.login(request);
        ResponseCookie cookie = refreshTokenService.buildRefreshCookie(response.getRefreshToken(),
                httpRequest != null && httpRequest.isSecure());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@CookieValue(name = "refreshToken", required = false) String cookieRefreshToken,
                                                @RequestBody(required = false) RefreshTokenRequest request,
                                                @RequestHeader(value = "Authorization", required = false) String authHeader,
                                                HttpServletRequest httpRequest) {
        String token = cookieRefreshToken;
        if ((token == null || token.isBlank()) && request != null) {
            token = request.getRefreshToken();
        }
        if ((token == null || token.isBlank()) && authHeader != null && authHeader.startsWith("Bearer ")) {
            token = authHeader.substring(7);
        }
        if (token == null || token.isBlank()) {
            throw new com.MOOC.OnlineLearningPlatfrom.Exception.BadRequestException("Refresh token is required");
        }
        AuthResponse response = authService.refreshToken(token);
        ResponseCookie cookie = refreshTokenService.buildRefreshCookie(response.getRefreshToken(),
                httpRequest != null && httpRequest.isSecure());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(@CookieValue(name = "refreshToken", required = false) String cookieRefreshToken,
                                                      @RequestBody(required = false) RefreshTokenRequest request,
                                                      HttpServletRequest httpRequest) {
        String token = cookieRefreshToken;
        if ((token == null || token.isBlank()) && request != null) {
            token = request.getRefreshToken();
        }
        if (token != null && !token.isBlank()) {
            refreshTokenService.revokeToken(token);
        }
        ResponseCookie cookie = refreshTokenService.buildCleanRefreshCookie(httpRequest != null && httpRequest.isSecure());
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Map.of("message", "Logged out successfully"));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponseDto> me(@AuthenticationPrincipal CustomUserDetails principal) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(authService.currentUser(principal.getUsername()));
    }


    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        String resetToken = authService.forgotPassword(request);
        Map<String, String> body = new java.util.HashMap<>();
        // H-06: truthful — nothing is e-mailed yet (Docs/runbooks/token-compromise.md §1b).
        body.put("message", "If an account exists for that email, a password reset code has been issued.");
        // H-06: no e-mail delivery exists yet. Only demo/test return the token (so the flow stays
        // usable there); anywhere else that would let anyone reset any account by e-mail address.
        if (exposeResetToken && resetToken != null) {
            body.put("resetToken", resetToken);
        }
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(body);
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(Map.of("message", "Password has been reset successfully."));
    }

    @PostMapping("/verify-college")
    public ResponseEntity<UserResponseDto> verifyCollege(@AuthenticationPrincipal CustomUserDetails principal,
                                                           @RequestBody VerifyCollegeRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(authService.verifyCollege(principal.getUsername(), request));
    }
}
