package com.radhika.shop.web;

import com.radhika.shop.dto.Dtos.CreateCashierRequest;
import com.radhika.shop.dto.Dtos.UserResponse;
import com.radhika.shop.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/cashiers")
    @PreAuthorize("hasRole('OWNER')")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse createCashier(@Valid @RequestBody CreateCashierRequest request) {
        return userService.createCashier(request);
    }
}
