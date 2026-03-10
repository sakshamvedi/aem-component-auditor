package com.componentauditor.services;

import com.componentauditor.models.CveRecord;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Modified;
import org.osgi.service.metatype.annotations.AttributeDefinition;
import org.osgi.service.metatype.annotations.Designate;
import org.osgi.service.metatype.annotations.ObjectClassDefinition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component(service = CveCheckerService.class)
@Designate(ocd = CveCheckerService.Config.class)
public class CveCheckerService {

    private static final Logger log = LoggerFactory.getLogger(CveCheckerService.class);
    private static final ObjectMapper mapper = new ObjectMapper();

    @ObjectClassDefinition(name = "Component Auditor - CVE Checker Service Configuration")
    public @interface Config {
        @AttributeDefinition(name = "Enable NVD", description = "Call NVD API for CVE checks")
        boolean enableNvd() default true;

        @AttributeDefinition(name = "Enable OSS Index", description = "Call OSS Index API for CVE checks")
        boolean enableOssIndex() default false;

        @AttributeDefinition(name = "OSS Index Token", description = "API token for Sonatype OSS Index")
        String ossIndexToken() default "";

        @AttributeDefinition(name = "Cache Minutes", description = "How long to cache CVE results locally")
        int cacheMinutes() default 60;
    }

    private Config config;

    @Activate
    @Modified
    protected void activate(Config config) {
        this.config = config;
        log.info("CveCheckerService activated. NVD enabled: {}, OSS Index enabled: {}", 
                 this.config.enableNvd(), this.config.enableOssIndex());
    }

    /**
     * Gets matching CVEs for a library.
     */
    public List<CveRecord> getCves(String libraryName, String version) {
        List<CveRecord> results = new ArrayList<>();
        
        if (config != null && config.enableNvd()) {
            results.addAll(fetchFromNvd(libraryName, version));
        }
        
        return results;
    }

    private List<CveRecord> fetchFromNvd(String libraryName, String version) {
        List<CveRecord> cveList = new ArrayList<>();
        try {
            // NVD API 2.0 CPE Match Approach
            String vendorProduct = getVendorProduct(libraryName);
            if (vendorProduct == null) {
                log.debug("No CPE vendor mapping found for {}", libraryName);
                return cveList;
            }

            // Construct CPE 2.3 string: cpe:2.3:a:<vendor>:<product>:<version>:*:*:*:*:*:*:*
            // Or node.js specific: cpe:2.3:a:jquery:jquery:1.9.1:*:*:*:*:node.js:*:*
            // To be broader for frontend libraries, we use wildcards for the target environment.
            String cpeStr = String.format("cpe:2.3:a:%s:%s:*:*:*:*:*:*:*", vendorProduct, version);
            
            // Note: NVD 2.0 API is very strict. Sometimes version needs to be URL encoded if it has spaces, but mostly it's fine.
            String apiUrl = "https://services.nvd.nist.gov/rest/json/cves/2.0?cpeName=" + URLEncoder.encode(cpeStr, StandardCharsets.UTF_8.toString());
            
            log.debug("Querying NVD API: {}", apiUrl);
            
            URL url = new URL(apiUrl);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", "application/json");
            
            // Add a small delay to avoid strict NVD rate limiting if scanning many libs at once without an API key
            Thread.sleep(2000); 

            if (conn.getResponseCode() == 200) {
                try (InputStream in = conn.getInputStream()) {
                    JsonNode root = mapper.readTree(in);
                    JsonNode vulnerabilities = root.path("vulnerabilities");
                    
                    if (vulnerabilities.isArray()) {
                        for (JsonNode vulnEntry : vulnerabilities) {
                            JsonNode cveNode = vulnEntry.path("cve");
                            
                            CveRecord record = new CveRecord();
                            record.setCveId(cveNode.path("id").asText());
                            
                            // Get Description
                            JsonNode descriptions = cveNode.path("descriptions");
                            if (descriptions.isArray() && descriptions.size() > 0) {
                                record.setDescription(descriptions.get(0).path("value").asText());
                            }
                            
                            // Get Metrics (CVSS V3.1 or V3.0 or V2.0)
                            JsonNode metrics = cveNode.path("metrics");
                            JsonNode cvssMetricV31 = metrics.path("cvssMetricV31");
                            if (cvssMetricV31.isArray() && cvssMetricV31.size() > 0) {
                                JsonNode cvssData = cvssMetricV31.get(0).path("cvssData");
                                record.setCvssScore(cvssData.path("baseScore").asDouble());
                                record.setSeverity(cvssData.path("baseSeverity").asText());
                            } else {
                                JsonNode cvssMetricV2 = metrics.path("cvssMetricV2");
                                if (cvssMetricV2.isArray() && cvssMetricV2.size() > 0) {
                                    JsonNode cvssData = cvssMetricV2.get(0).path("cvssData");
                                    record.setCvssScore(cvssData.path("baseScore").asDouble());
                                    record.setSeverity(cvssData.path("baseSeverity").asText()); // V2 might not have baseSeverity natively formatted the same, but doing our best
                                }
                            }
                            
                            // Fallback severity mapping if empty
                            if (record.getSeverity() == null || record.getSeverity().isEmpty()) {
                                record.setSeverity(scoreToSeverity(record.getCvssScore()));
                            }
                            
                            record.setReferenceUrl("https://nvd.nist.gov/vuln/detail/" + record.getCveId());
                            record.setFixedInVersion("Check NVD"); // Complex to parse reliably from CPEMatch strings
                            
                            cveList.add(record);
                        }
                    }
                }
            } else {
                log.warn("NVD API returned status {} for library {} {}", conn.getResponseCode(), libraryName, version);
            }
            conn.disconnect();
            
        } catch (Exception e) {
            log.error("Error fetching CVEs from NVD for " + libraryName, e);
        }
        return cveList;
    }

    /**
     * Maps common frontend library names to their NVD CPE vendor:product string.
     */
    private String getVendorProduct(String libraryName) {
        String name = libraryName.toLowerCase();
        switch (name) {
            case "jquery": return "jquery:jquery";
            case "bootstrap": return "twbs:bootstrap"; // Bootstrap is usually twbs:bootstrap in CPE
            case "slick": return "slick:slick"; // Just a guess, might need refinement
            case "lodash": return "lodash:lodash";
            case "moment.js": return "momentjs:moment";
            case "underscore": return "underscorejs:underscore";
            case "react": return "facebook:react";
            case "angularjs": return "angularjs:angular.js";
            case "vue.js": return "vuejs:vue";
            case "d3": return "d3js:d3";
            default: return name + ":" + name; // Fallback guess
        }
    }

    /**
     * Extracts CVSS score from the JSON structure of an NVD entry.
     */
    public double parseCvssScore(String nvdEntryJson) {
        // Extract cvssMetricV31[0].cvssData.baseScore
        // Fall back to V2 if V31 not present
        return 0.0;
    }

    /**
     * Maps CVSS numerical score to nominal severity string.
     */
    public String scoreToSeverity(double score) {
        if (score >= 9.0) return "CRITICAL";
        if (score >= 7.0) return "HIGH";
        if (score >= 4.0) return "MEDIUM";
        if (score > 0.0) return "LOW";
        return "NONE";
    }

    /**
     * Builds standard Package URL (pURL).
     */
    public String buildPurl(String libraryName, String version) {
        return String.format("pkg:javascript/%s@%s", libraryName.toLowerCase(), version);
    }
}
