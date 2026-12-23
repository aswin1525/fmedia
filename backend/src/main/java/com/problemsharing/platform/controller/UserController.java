package com.problemsharing.platform.controller;

import com.problemsharing.platform.dto.UserProfileDto;
import com.problemsharing.platform.dto.UserProfileUpdateRequest;
import com.problemsharing.platform.exception.ApiException;
import com.problemsharing.platform.model.ProblemPost;
import com.problemsharing.platform.model.User;
import com.problemsharing.platform.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;

@RestController
@RequestMapping("/api/users")
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/init")
    public User initUser(@RequestParam(required = false) String alias) {
        return userService.getOrCreateAnonymousUser(alias);
    }

    @GetMapping("/{alias}/profile")
    public UserProfileDto getUserProfile(@PathVariable String alias) {
        return userService.getUserProfile(alias);
    }

    @PutMapping("/{alias}/profile")
    public User updateUserProfile(@PathVariable String alias, @RequestBody UserProfileUpdateRequest request, Principal principal) {
        requireOwnAccount(alias, principal);
        return userService.updateUserProfile(alias, request);
    }

    @PutMapping("/{oldAlias}/alias")
    public User changeUserAlias(@PathVariable String oldAlias, @RequestParam String newAlias, Principal principal) {
        requireOwnAccount(oldAlias, principal);
        return userService.changeUserAlias(oldAlias, newAlias);
    }

    @GetMapping("/{alias}/posts")
    public List<ProblemPost> getUserPosts(@PathVariable String alias) {
        return userService.getUserPosts(alias);
    }

    private void requireOwnAccount(String alias, Principal principal) {
        if (!alias.equals(principal.getName())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You can only change your own account.");
        }
    }
}
