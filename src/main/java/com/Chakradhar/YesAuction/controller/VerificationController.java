package com.Chakradhar.YesAuction.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.Chakradhar.YesAuction.dto.SendOtpRequest;
import com.Chakradhar.YesAuction.dto.VerifyOtpRequest;
import com.Chakradhar.YesAuction.entity.User;
import com.Chakradhar.YesAuction.service.VerificationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/verification")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class VerificationController {

    private final VerificationService verificationService;

    @PostMapping("/mobile/send-otp")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> sendMobileOtp(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody SendOtpRequest request) {

        verificationService.sendMobileOtp(user, request.getMobileNumber());
        return ResponseEntity.ok("OTP sent successfully");
    }

    @PostMapping("/mobile/verify")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<String> verifyMobileOtp(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody VerifyOtpRequest request) {

        verificationService.verifyMobileOtp(user, request.getMobileNumber(), request.getOtp());
        return ResponseEntity.ok("Mobile number verified successfully");
    }
}