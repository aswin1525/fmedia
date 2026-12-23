package com.problemsharing.platform.controller;

import com.problemsharing.platform.service.FollowService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/follows")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @PostMapping("/{targetAlias}")
    public Map<String, Boolean> toggleFollow(@PathVariable String targetAlias, Principal principal) {
        return Map.of("following", followService.toggleFollow(principal.getName(), targetAlias));
    }

    @GetMapping("/{alias}/status")
    public ResponseEntity<?> getFollowStatus(@PathVariable String alias, Principal principal) {
        boolean isFollowing = followService.isFollowing(principal.getName(), alias);
        return ResponseEntity.ok(Map.of("following", isFollowing));
    }

    @GetMapping("/{alias}/counts")
    public ResponseEntity<?> getFollowCounts(@PathVariable String alias) {
        return ResponseEntity.ok(followService.getFollowCounts(alias));
    }
}
