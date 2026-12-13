package com.solarsense.controller;

import com.solarsense.entity.CleaningRecord;
import com.solarsense.service.SensorService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.Map;

@Controller
public class CleaningController {

    private final SensorService sensorService;

    public CleaningController(SensorService sensorService) {
        this.sensorService = sensorService;
    }

    @GetMapping("/cleaning")
    public String showCleaningPage(Model model) {
        Map<String, Object> summary = sensorService.getDashboardSummary();
        model.addAllAttributes(summary);
        model.addAttribute("activePage", "cleaning");
        model.addAttribute("cleaningRecords", sensorService.getAllCleaningRecords());
        model.addAttribute("defaultCleaningCost", sensorService.getDefaultCleaningCost());
        return "cleaning";
    }

    @PostMapping(value = "/cleaning/complete", consumes = "!" + MediaType.APPLICATION_JSON_VALUE)
    public String completeCleaningForm(
            @RequestParam(required = false) Double cleaningCost,
            @RequestParam(required = false, defaultValue = "") String notes,
            RedirectAttributes redirectAttributes) {
        sensorService.recordCleaning(cleaningCost, notes);
        redirectAttributes.addFlashAttribute("successMessage",
                "Cleaning recorded and simulated dust reset command queued for ESP32.");
        return "redirect:/cleaning";
    }

    @PostMapping(value = "/cleaning/complete", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> completeCleaningApi(
            @RequestBody(required = false) Map<String, Object> payload) {
        Double cost = null;
        String notes = "";
        if (payload != null) {
            Object rawCost = payload.get("cleaningCost");
            if (rawCost instanceof Number number) {
                cost = number.doubleValue();
            } else if (rawCost instanceof String str && !str.isBlank()) {
                try {
                    cost = Double.parseDouble(str.trim());
                } catch (NumberFormatException ex) {
                    throw new IllegalArgumentException("cleaningCost must be a valid number");
                }
            }
            Object rawNotes = payload.get("notes");
            if (rawNotes != null) {
                notes = rawNotes.toString();
            }
        }
        if (cost != null && cost < 0) {
            throw new IllegalArgumentException("cleaningCost must be >= 0");
        }

        CleaningRecord saved = sensorService.recordCleaning(cost, notes);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("record", saved);
        response.put("commandStatus", sensorService.getCommandStatusMap());
        response.put("message", "Cleaning recorded and RESET_DUST command queued for ESP32.");
        return ResponseEntity.ok(response);
    }

    @PostMapping("/cleaning/reset-command")
    public String triggerResetCommand(RedirectAttributes redirectAttributes) {
        sensorService.queueResetCommand("MANUAL");
        redirectAttributes.addFlashAttribute("successMessage",
                "Water spray & motor wiper cleaning command queued for ESP32_SOLAR_001.");
        return "redirect:/cleaning";
    }

    @PostMapping("/cleaning/auto-clean/toggle")
    public String toggleAutoClean(RedirectAttributes redirectAttributes) {
        boolean enabled = sensorService.toggleAutoClean();
        redirectAttributes.addFlashAttribute("successMessage",
                enabled
                        ? "Auto-cleaning enabled: water spray & motor wiper will trigger automatically on sustained low power with dust."
                        : "Auto-cleaning paused: manual cleaning confirmation required.");
        return "redirect:/cleaning";
    }
}
