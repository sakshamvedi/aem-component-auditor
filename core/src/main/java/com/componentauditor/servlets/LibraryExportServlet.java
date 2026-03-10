package com.componentauditor.servlets;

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
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

@Component(
    service = Servlet.class,
    property = {
        "sling.servlet.methods=GET",
        "sling.servlet.paths=/bin/component-auditor/library-export"
    }
)
public class LibraryExportServlet extends SlingSafeMethodsServlet {

    private static final Logger log = LoggerFactory.getLogger(LibraryExportServlet.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Reference
    private LibraryRegistryService libraryRegistryService;

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) 
            throws ServletException, IOException {
        
        String format = request.getParameter("format");
        if (format == null) {
            format = "json";
        }

        List<DetectedLibrary> libraries = libraryRegistryService != null ? 
            libraryRegistryService.getAllLibraries() : List.of();

        if ("csv".equalsIgnoreCase(format)) {
            exportCsv(response, libraries);
        } else {
            exportJson(response, libraries);
        }
    }

    private void exportCsv(SlingHttpServletResponse response, List<DetectedLibrary> libraries) throws IOException {
        String dateStr = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"library-audit-" + dateStr + ".csv\"");
        response.setCharacterEncoding("UTF-8");

        PrintWriter writer = response.getWriter();
        writer.println("Library,Version,Latest,License,LicenseRisk,CVE Count,Highest Severity,Component,Last Scanned");

        for (DetectedLibrary lib : libraries) {
            int cveCount = lib.getCves() != null ? lib.getCves().size() : 0;
            String highestSeverity = "NONE";
            if (lib.getCves() != null && !lib.getCves().isEmpty()) {
                highestSeverity = lib.getCves().get(0).getSeverity(); // Assumes sorted
            }

            writer.printf("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%d\",\"%s\",\"%s\",\"%s\"\n",
                escapeCsv(lib.getLibraryName()),
                escapeCsv(lib.getDetectedVersion()),
                escapeCsv(lib.getLatestVersion()),
                escapeCsv(lib.getLicenseType()),
                lib.isLicenseRisk(),
                cveCount,
                highestSeverity,
                escapeCsv(lib.getComponentResourceType()),
                escapeCsv(lib.getLastScanned())
            );
        }
    }

    private void exportJson(SlingHttpServletResponse response, List<DetectedLibrary> libraries) throws IOException {
        String dateStr = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        response.setContentType("application/json");
        response.setHeader("Content-Disposition", "attachment; filename=\"library-audit-" + dateStr + ".json\"");
        response.setCharacterEncoding("UTF-8");

        response.getWriter().write(mapper.writeValueAsString(libraries));
    }

    private String escapeCsv(String value) {
        if (value == null) return "";
        return value.replace("\"", "\"\"");
    }
}
