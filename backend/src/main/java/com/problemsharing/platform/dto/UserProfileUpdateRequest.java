package com.problemsharing.platform.dto;

import lombok.Data;

/** Fields left out of the request stay null, which means "keep the current value". */
@Data
public class UserProfileUpdateRequest {
    private String bio;
    private Boolean profileVisible;
    private Boolean allowAiAnalysis;
    private Boolean commentNotifications;
}
