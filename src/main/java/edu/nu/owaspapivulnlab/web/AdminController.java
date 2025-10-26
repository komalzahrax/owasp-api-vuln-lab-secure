package edu.nu.owaspapivulnlab.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.management.ManagementFactory;
import java.lang.management.RuntimeMXBean;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    // ✅ FIX: Restrict access to ADMIN only
    // Requires proper JWT token with role: ADMIN
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/metrics")
    public Map<String, Object> getMetrics() {
        RuntimeMXBean runtime = ManagementFactory.getRuntimeMXBean();

        Map<String, Object> metrics = new HashMap<>();
        metrics.put("uptimeMs", runtime.getUptime());
        metrics.put("javaVersion", System.getProperty("java.version"));
        metrics.put("threads", ManagementFactory.getThreadMXBean().getThreadCount());

        // ✅ FIX: Don’t expose detailed internal data
        metrics.put("status", "Server running normally");

        return metrics;
    }
}
