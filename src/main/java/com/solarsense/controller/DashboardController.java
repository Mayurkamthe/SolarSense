package com.solarsense.controller;

import com.solarsense.entity.SensorData;
import com.solarsense.service.SensorService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.time.LocalDate;
import java.util.Map;

@Controller
public class DashboardController {

    private final SensorService sensorService;

    public DashboardController(SensorService sensorService) {
        this.sensorService = sensorService;
    }

    @GetMapping({"/", "/dashboard"})
    public String showDashboard(Model model) {
        Map<String, Object> summary = sensorService.getDashboardSummary();
        model.addAllAttributes(summary);
        model.addAttribute("activePage", "overview");
        model.addAttribute("defaultCleaningCost", sensorService.getDefaultCleaningCost());
        return "dashboard";
    }

    @GetMapping("/history")
    public String showHistory(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size,
            Model model) {

        Page<SensorData> readingsPage = sensorService.getHistory(startDate, endDate, page, size);
        Map<String, Object> summary = sensorService.getDashboardSummary();

        model.addAttribute("activePage", "history");
        model.addAttribute("deviceOnline", summary.get("deviceOnline"));
        model.addAttribute("lastUpdated", summary.get("lastUpdated"));
        model.addAttribute("readingsPage", readingsPage);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("currentPage", readingsPage.getNumber());
        model.addAttribute("pageSize", readingsPage.getSize());
        return "history";
    }

    @GetMapping("/api/dashboard")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getDashboardApi() {
        return ResponseEntity.ok(sensorService.getDashboardSummary());
    }

    @GetMapping("/api/chart-data")
    @ResponseBody
    public ResponseEntity<Map<String, Object>> getChartDataApi() {
        return ResponseEntity.ok(sensorService.getChartData());
    }
}
