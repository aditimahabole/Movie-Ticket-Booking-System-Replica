package com.bookmyevent.userservice.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.bookmyevent.userservice.dto.UserRequest;
import com.bookmyevent.userservice.dto.UserResponse;
import com.bookmyevent.userservice.service.UserService;

import jakarta.validation.Valid;

// @RestController = @Controller + @ResponseBody -> return values are sent as JSON
// @RequestMapping -> URL prefix for all endpoints; /v1 = API versioning
@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    // private final -> encapsulated and cannot be reassigned
    private final UserService userService;

    // Constructor injection: Spring passes the UserService bean in
    public UserController(UserService userService) {
        this.userService = userService;
    }

    // POST /api/v1/users
    // @RequestBody -> JSON body to UserRequest; @Valid -> run validation first
    // Returns 201 Created for a newly created resource
    @PostMapping
    public ResponseEntity<UserResponse> register(@Valid @RequestBody UserRequest request) {
        UserResponse response = userService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // GET /api/v1/users/{id} -> @PathVariable binds {id} from the URL
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getById(id));
    }
}
