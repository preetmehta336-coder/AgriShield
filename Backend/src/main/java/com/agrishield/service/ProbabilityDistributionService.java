package com.agrishield.service;

import org.springframework.stereotype.Service;

@Service
public class ProbabilityDistributionService {

    /**
     * 1. Bernoulli Distribution:
     * Represents probability (p) of a single farmer submitting a claim under El Niño conditions.
     */
    public double calculateBernoulliProbability(String elNinoIntensity, String crop) {
        double baseP = 0.12;
        String normalizedIntensity = elNinoIntensity == null ? "" : elNinoIntensity.trim();
        String normalizedCrop = crop == null ? "" : crop.trim();

        switch (normalizedIntensity) {
            case "Weak":
                baseP += 0.08;
                break;
            case "Moderate":
                baseP += 0.18;
                break;
            case "Strong":
                baseP += 0.28;
                break;
            case "Very Strong":
                baseP += 0.38;
                break;
            default: // Neutral or unspecified
                baseP += 0.02;
                break;
        }

        if (normalizedCrop.equalsIgnoreCase("Soybean") || normalizedCrop.equalsIgnoreCase("Cotton")) {
            baseP += 0.05;
        }

        return Math.min(Math.max(baseP, 0.05), 0.95);
    }

    /**
     * 2. Binomial Distribution:
     * Expected number of claims E[X] = n * p across all N insured farmers.
     */
    public int calculateBinomialExpectedClaims(int n, double p) {
        int safeN = Math.max(0, n);
        double safeP = Math.min(Math.max(p, 0.0), 1.0);
        return (int) Math.round(safeN * safeP);
    }

    /**
     * 3. Poisson Distribution:
     * Estimates claim arrival intensity over period (Lambda = n * p).
     */
    public double calculatePoissonRate(int n, double p) {
        int safeN = Math.max(0, n);
        double safeP = Math.min(Math.max(p, 0.0), 1.0);
        return safeN * safeP;
    }

    public String classifyRisk(double claimProbability) {
        if (claimProbability > 0.40) {
            return "HIGH";
        } else if (claimProbability > 0.25) {
            return "MEDIUM";
        } else {
            return "LOW";
        }
    }
}