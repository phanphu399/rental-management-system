package com.rental.user.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.rental.security.usercontext.CurrentUser;
import com.rental.security.usercontext.CurrentUserParameter;
import com.rental.user.application.AuthService;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final AuthService authService;

    public UserController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/me")
    public MeResponse me(@CurrentUserParameter CurrentUser currentUser) {
        return authService.me(currentUser);
    }
}
