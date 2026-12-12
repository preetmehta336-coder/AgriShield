package com.agrishield.controller;

import com.agrishield.model.PredictRequest;
import com.agrishield.model.PredictResponse;
import com.agrishield.service.ProbabilityDistributionService;
import com.agrishield.service.AgricultureDataService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "*")
public class PredictionController {

    @Autowired
    private ProbabilityDistributionService distributionService;

    @Autowired
    private AgricultureDataService agricultureDataService;

    // ==========================================
    // 1. CLAIM PREDICTION ENDPOINT
    // ==========================================
    @PostMapping("/predict")
    public ResponseEntity<?> predictClaims(
            @RequestBody(required = false) PredictRequest request) {

        if (request == null || request.getInsuredFarmers() <= 0 || request.getSumInsured() <= 0) {
            return ResponseEntity.badRequest().body(
                    Map.of("error", "insuredFarmers and sumInsured must be positive values.")
            );
        }

        double p = distributionService.calculateBernoulliProbability(
                request.getElNinoIntensity(),
                request.getCrop()
        );

        int expectedClaims =
                distributionService.calculateBinomialExpectedClaims(
                        request.getInsuredFarmers(),
                        p
                );

        double lambda = distributionService.calculatePoissonRate(
                request.getInsuredFarmers(),
                p
        );

        double payout = expectedClaims * request.getSumInsured();

        String risk = distributionService.classifyRisk(p);

        return ResponseEntity.ok(new PredictResponse(
                p,
                expectedClaims,
                payout,
                request.getInsuredFarmers(),
                request.getSumInsured(),
                risk,
                lambda
        ));
    }

    // ==========================================
    // 2. DASHBOARD METRICS ENDPOINT
    // ==========================================
    @GetMapping("/dashboard")
    public Map<String, Object> getDashboardMetrics() {

        Map<String, Object> metrics = new LinkedHashMap<>();

        long totalFarmers = agricultureDataService.getLatestPmfbyTotalFarmers();
        long totalClaims = agricultureDataService.getTotalClaimsPaid();
        Optional<Double> latestOni = agricultureDataService.getLatestOniValue();

        String currentOni = latestOni
                .map(v -> String.format(Locale.US, "%+.2f °C", v))
                .orElse("Unavailable");
        String overallRisk = latestOni
                .map(v -> v >= 1.5 ? "HIGH" : (v >= 0.5 ? "MEDIUM" : "LOW"))
                .orElse("Unavailable");

        metrics.put("totalFarmers", totalFarmers);
        metrics.put("totalClaims", totalClaims);
        metrics.put("currentONI", currentOni);
        metrics.put("overallRisk", overallRisk);

        return metrics;
    }

    // ==========================================
    // 3. DATASET AVAILABILITY ENDPOINT
    // ==========================================
    @GetMapping("/datasets/status")
    public Map<String, Boolean> getDatasetStatus() {

        Map<String, Boolean> status = new LinkedHashMap<>();

        status.put(
                "pmfby",
                agricultureDataService.datasetExists(
                        "state-level-pmfby.csv"
                )
        );

        status.put(
                "rainfall",
                agricultureDataService.datasetExists(
                        "rainfall_statewise_daily_imd.csv"
                )
        );

        status.put(
                "oni",
                agricultureDataService.datasetExists(
                        "oni_data.txt"
                )
        );

        status.put(
                "claims",
                agricultureDataService.datasetExists(
                        "claims_by_state_year_with_oni.csv"
                )
        );

        return status;
    }
}
