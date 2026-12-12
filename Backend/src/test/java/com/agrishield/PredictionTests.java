package com.agrishield;

import com.agrishield.service.AgricultureDataService;
import com.agrishield.service.ProbabilityDistributionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.greaterThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PredictionTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ProbabilityDistributionService distributionService;

    @Autowired
    private AgricultureDataService agricultureDataService;

    @Test
    void probabilityServiceHandlesNullAndKnownInputs() {
        assertEquals(0.35, distributionService.calculateBernoulliProbability("Moderate", "Soybean"), 1e-6);
        assertEquals(0.45, distributionService.calculateBernoulliProbability("Strong", "Cotton"), 1e-6);
        assertEquals(0.14, distributionService.calculateBernoulliProbability(null, null), 1e-6);
        assertEquals("MEDIUM", distributionService.classifyRisk(0.35));
        assertEquals("HIGH", distributionService.classifyRisk(0.45));
        assertEquals("LOW", distributionService.classifyRisk(0.14));
    }

    @Test
    void homeAndFormPredictWorkEndToEnd() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("35.0%")))
                .andExpect(content().string(containsString("MEDIUM RISK")));

        mockMvc.perform(post("/predict")
                        .param("state", "Gujarat")
                        .param("crop", "Cotton")
                        .param("season", "Rabi")
                        .param("elNinoIntensity", "Strong")
                        .param("insuredFarmers", "2000")
                        .param("sumInsured", "50000"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("45.0%")))
                .andExpect(content().string(containsString("900")))
                .andExpect(content().string(containsString("HIGH RISK")));
    }

    @Test
    void apiPredictAndDashboardReturnValidResponses() throws Exception {
        mockMvc.perform(post("/api/predict")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"state\":\"Maharashtra\",\"crop\":\"Soybean\",\"season\":\"Kharif\",\"elNinoIntensity\":\"Strong\",\"insuredFarmers\":1000,\"sumInsured\":45000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claimProbability").value(0.45))
                .andExpect(jsonPath("$.expectedClaims").value(450))
                .andExpect(jsonPath("$.riskLevel").value("HIGH"));

        mockMvc.perform(post("/api/predict")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"insuredFarmers\":0,\"sumInsured\":45000}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFarmers", greaterThan(0)))
                .andExpect(jsonPath("$.totalClaims", greaterThan(0)));
    }
}
