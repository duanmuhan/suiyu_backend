package com.suiyu.controller;

import org.springframework.web.bind.annotation.*;

@RestController
public class AvatarController {
    @GetMapping(value="/api/avatar/{seed:[a-f0-9]{10}}.svg", produces="image/svg+xml")
    public String avatar(@PathVariable String seed) {
        long n = Long.parseLong(seed, 16);
        return """
            <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 100 100">
              <circle cx="50" cy="50" r="50" fill="hsl(%d,65%%,84%%)"/>
              <g transform="rotate(%d 50 50)">
                <path fill="white" d="M17 56L22 21 41 35Q50 33 59 35L78 21 83 56C87 97 13 97 17 56"/>
                <g fill="#253543"><circle cx="36" cy="55" r="4"/><circle cx="64" cy="55" r="4"/></g>
                <path d="M44 65Q50 72 56 65" fill="none" stroke="#253543" stroke-width="3" stroke-linecap="round"/>
              </g>
            </svg>
            """.formatted(n % 360, n / 360 % 41 - 20);
    }
}

