package com.componentauditor.servlets;

import com.componentauditor.services.DeprecationService;
import com.google.gson.Gson;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.SlingAllMethodsServlet;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import javax.servlet.Servlet;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Component(service = Servlet.class, property = {
        "sling.servlet.paths=/bin/component-auditor/deprecate",
        "sling.servlet.methods=POST"
})
public class DeprecationServlet extends SlingAllMethodsServlet {
    
    @Reference
    private DeprecationService deprecationService;
    
    @Override
    protected void doPost(SlingHttpServletRequest request, SlingHttpServletResponse response) throws IOException {
        String resourceType = request.getParameter("resourceType");
        String action = request.getParameter("action");
        String reason = request.getParameter("reason");
        String deprecatedBy = request.getResourceResolver().getUserID();
        
        Map<String, String> result = new HashMap<>();
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        Gson gson = new Gson();
        
        if (resourceType == null || resourceType.isEmpty() || action == null || action.isEmpty()) {
            response.setStatus(SlingHttpServletResponse.SC_BAD_REQUEST);
            result.put("error", "Missing required parameters");
            response.getWriter().write(gson.toJson(result));
            return;
        }
        
        if ("mark".equals(action)) {
            deprecationService.markDeprecated(resourceType, reason, deprecatedBy);
            result.put("status", "ok");
        } else if ("remove".equals(action)) {
            deprecationService.removeDeprecation(resourceType);
            result.put("status", "ok");
        } else {
            response.setStatus(SlingHttpServletResponse.SC_BAD_REQUEST);
            result.put("error", "Invalid action");
        }
        
        response.getWriter().write(gson.toJson(result));
    }
}
