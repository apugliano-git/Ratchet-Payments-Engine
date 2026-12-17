package com.ratchet.reservation.controller;

import com.ratchet.reservation.exception.InvalidHoldStateException;
import com.ratchet.reservation.exception.HoldNotFoundException;
import com.ratchet.reservation.service.HoldService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/internal/holds")
public class InternalHoldController {

    private final HoldService holdService;

    public InternalHoldController(HoldService holdService) {
        this.holdService = holdService;
    }

    // Lo llama payment-service. Protegido por el token compartido (ver SecurityConfig).
    @PostMapping("/{holdId}/confirm")
    public ResponseEntity<Void> confirmHold(@PathVariable("holdId") UUID holdId) {
        try {
            holdService.confirm(holdId);
            return ResponseEntity.ok().build();
        } catch (InvalidHoldStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        } catch (HoldNotFoundException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
