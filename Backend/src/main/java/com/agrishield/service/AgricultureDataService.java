package com.agrishield.service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
public class AgricultureDataService {

    @Value("${agrishield.data.directory}")
    private String dataDirectory;

    private Path resolveDataFile(String fileName) {
        Path configured = Paths.get(dataDirectory, fileName);
        if (Files.isRegularFile(configured)) {
            return configured;
        }
        Path localData = Paths.get("data", fileName);
        if (Files.isRegularFile(localData)) {
            return localData;
        }
        Path parentData = Paths.get("..", "data", fileName);
        if (Files.isRegularFile(parentData)) {
            return parentData;
        }
        return configured;
    }

    public long countDataRows(String fileName) throws IOException {
        Path filePath = resolveDataFile(fileName);

        if (!Files.exists(filePath)) {
            throw new IOException(
                "Dataset not found: " + filePath
            );
        }

        try (Stream<String> lines = Files.lines(filePath)) {
            return Math.max(0, lines.count() - 1);
        }
    }

    public boolean datasetExists(String fileName) {
        return Files.isRegularFile(resolveDataFile(fileName));
    }

    public Optional<Double> getLatestOniValue() {
        Path oniPath = resolveDataFile("oni_data.txt");
        if (!Files.isRegularFile(oniPath)) {
            return Optional.empty();
        }
        try {
            List<String> lines = Files.readAllLines(oniPath, StandardCharsets.UTF_8);
            Double latest = null;
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                String[] parts = trimmed.split("\\s+");
                if (parts.length < 13 || !parts[0].matches("\\d{4}")) {
                    continue;
                }
                for (int i = 1; i <= 12; i++) {
                    try {
                        double val = Double.parseDouble(parts[i]);
                        if (val > -10.0 && val < 10.0) {
                            latest = val;
                        }
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
            return Optional.ofNullable(latest);
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public long getLatestPmfbyTotalFarmers() {
        Path pmfbyPath = resolveDataFile("state-level-pmfby.csv");
        if (!Files.isRegularFile(pmfbyPath)) {
            return 0L;
        }
        try (Reader reader = Files.newBufferedReader(pmfbyPath, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build().parse(reader)) {
            int latestYear = -1;
            double total = 0.0;
            for (CSVRecord record : parser) {
                String yearStr = record.get("year");
                String farmerStr = record.get("farmer_count");
                if (yearStr == null || yearStr.length() < 4 || farmerStr == null || farmerStr.isBlank()) {
                    continue;
                }
                int year;
                double farmers;
                try {
                    year = Integer.parseInt(yearStr.substring(0, 4));
                    farmers = Double.parseDouble(farmerStr.trim());
                } catch (NumberFormatException e) {
                    continue;
                }
                if (farmers < 0) {
                    continue;
                }
                if (year > latestYear) {
                    latestYear = year;
                    total = farmers;
                } else if (year == latestYear) {
                    total += farmers;
                }
            }
            return Math.round(total);
        } catch (IOException e) {
            return 0L;
        }
    }

    public long getTotalClaimsPaid() {
        Path claimsPath = resolveDataFile("RS_Session_267_AU_513_A_to_C_iii.csv");
        if (!Files.isRegularFile(claimsPath)) {
            return 0L;
        }
        try (Reader reader = Files.newBufferedReader(claimsPath, StandardCharsets.UTF_8);
             CSVParser parser = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build().parse(reader)) {
            long stateSum = 0L;
            for (CSVRecord record : parser) {
                String state = record.get("State/UT");
                String claimsStr = record.get("Claims Paid");
                if (claimsStr == null || claimsStr.isBlank() || "NA".equalsIgnoreCase(claimsStr.trim())) {
                    continue;
                }
                try {
                    long value = Long.parseLong(claimsStr.trim());
                    if (state != null && "All India".equalsIgnoreCase(state.trim())) {
                        return value;
                    }
                    stateSum += value;
                } catch (NumberFormatException ignored) {
                }
            }
            return stateSum;
        } catch (IOException e) {
            return 0L;
        }
    }
}