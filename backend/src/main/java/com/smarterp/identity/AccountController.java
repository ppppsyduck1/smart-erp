package com.smarterp.identity;

import com.smarterp.common.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.security.core.Authentication;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class AccountController {
    private final AccountService service;

    public AccountController(AccountService service) {
        this.service = service;
    }

    record Credentials(@NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,40}") String username,
                       @NotBlank @Size(max = 72) String password) {}
    record Role(@NotBlank @Pattern(regexp = "ADMIN|STAFF") String role) {}
    record Change(@NotBlank String current, @NotBlank String next) {}
    record Reset(@NotBlank String next) {}

    @PutMapping("/auth/password")
    public Result<Void> change(Authentication auth, @Valid @RequestBody Change request) {
        service.change(Long.parseLong(auth.getName()),request.current(),request.next());
        return Result.ok(null);
    }

    @PutMapping("/users/{id}/password")
    @PreAuthorize("hasAuthority('user:manage')")
    public Result<Void> reset(@PathVariable long id, @Valid @RequestBody Reset request) {
        service.resetEmployee(id,request.next());
        return Result.ok(null);
    }

    @PostMapping("/auth/login")
    public Result<Map<String, Object>> login(@Valid @RequestBody Credentials request) {
        return Result.ok(Map.of("token", service.login(request.username(), request.password()), "expiresIn", 3600));
    }

    @GetMapping("/auth/me")
    public Result<Map<String, Object>> me(Authentication auth) {
        return Result.ok(Map.of("user", service.get(Long.parseLong(auth.getName())),
                "permissions", auth.getAuthorities().stream().map(Object::toString).sorted().toList()));
    }

    @GetMapping("/users")
    public Result<List<Account>> users() {
        return Result.ok(service.list());
    }

    @PostMapping("/users")
    public Result<Account> create(@Valid @RequestBody Credentials request) {
        return Result.ok(service.create(request.username(), request.password(), "STAFF"));
    }

    @PutMapping("/users/{id}/role")
    @PreAuthorize("hasAuthority('user:manage')")
    public Result<Void> update(@PathVariable long id, @Valid @RequestBody Role request) {
        service.setRole(id, request.role());
        return Result.ok(null);
    }
}
