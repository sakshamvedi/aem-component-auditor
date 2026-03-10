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
import java.util.List;

@Component(
    service = Servlet.class,
    property = {
        "sling.servlet.methods=GET",
        "sling.servlet.paths=/bin/component-auditor/libraries"
    }
)
public class LibraryScanServlet extends SlingSafeMethodsServlet {

    private static final Logger log = LoggerFactory.getLogger(LibraryScanServlet.class);
    private final ObjectMapper mapper = new ObjectMapper();

    @Reference
    private LibraryRegistryService libraryRegistryService;

    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) 
            throws ServletException, IOException {
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        String rescanParam = request.getParameter("rescan");
        if ("true".equalsIgnoreCase(rescanParam) && libraryRegistryService != null) {
            log.info("Forced rescan triggered via servlet parameter.");
            libraryRegistryService.triggerFullRescan();
        }

        List<DetectedLibrary> libraries = libraryRegistryService != null ? 
            libraryRegistryService.getAllLibraries() : List.of();

        // Write JSON response
        response.getWriter().write(mapper.writeValueAsString(libraries));
    }
}
