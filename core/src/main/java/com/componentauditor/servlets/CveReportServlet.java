package com.componentauditor.servlets;

import com.componentauditor.models.CveRecord;
import com.componentauditor.models.DetectedLibrary;
import com.componentauditor.services.LibraryRegistryService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Servlet;
import javax.servlet.ServletException;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component(
    service = Servlet.class,
    property = {
        "sling.servlet.methods=GET",
        "sling.servlet.paths=/bin/component-auditor/cve-report"
    }
)
public class CveReportServlet extends SlingSafeMethodsServlet {

    private static final Logger log = LoggerFactory.getLogger(CveReportServlet.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Reference
    private LibraryRegistryService libraryRegistryService;

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) 
            throws ServletException, IOException {
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        List<DetectedLibrary> libraries = libraryRegistryService != null ? 
            libraryRegistryService.getAllLibraries() : new ArrayList<>();

        Map<String, List<Map<String, Object>>> report = new HashMap<>();
        report.put("CRITICAL", new ArrayList<>());
        report.put("HIGH", new ArrayList<>());
        report.put("MEDIUM", new ArrayList<>());
        report.put("LOW", new ArrayList<>());

        int totalCves = 0;

        for (DetectedLibrary lib : libraries) {
            if (lib.getCves() != null && !lib.getCves().isEmpty()) {
                for (CveRecord cve : lib.getCves()) {
                    String severity = cve.getSeverity() != null ? cve.getSeverity() : "LOW";
                    
                    Map<String, Object> cveEntry = new HashMap<>();
                    cveEntry.put("cveId", cve.getCveId());
                    cveEntry.put("library", lib.getLibraryName() + " " + lib.getDetectedVersion());
                    cveEntry.put("score", cve.getCvssScore());
                    cveEntry.put("description", cve.getDescription());
                    cveEntry.put("fixedInVersion", cve.getFixedInVersion());
                    cveEntry.put("component", lib.getComponentResourceType());
                    cveEntry.put("referenceUrl", cve.getReferenceUrl());

                    if (report.containsKey(severity)) {
                        report.get(severity).add(cveEntry);
                        totalCves++;
                    }
                }
            }
        }

        Map<String, Object> responseData = new HashMap<>();
        responseData.put("summary", Map.of(
            "CRITICAL", report.get("CRITICAL").size(),
            "HIGH", report.get("HIGH").size(),
            "MEDIUM", report.get("MEDIUM").size(),
            "LOW", report.get("LOW").size(),
            "total", totalCves
        ));
        responseData.put("cves", report);

        response.getWriter().write(mapper.writeValueAsString(responseData));
    }
}
