package com.componentauditor.servlets;

import com.componentauditor.models.UsageRecord;
import com.componentauditor.services.ComponentUsageService;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import javax.servlet.Servlet;
import java.io.IOException;
import java.util.List;

@Component(service = Servlet.class, property = {
        "sling.servlet.paths=/bin/component-auditor/usage",
        "sling.servlet.methods=GET"
})
public class ComponentUsageServlet extends SlingSafeMethodsServlet {
    
    @Reference
    private ComponentUsageService usageService;
    
    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) throws IOException {
        String resourceType = request.getParameter("resourceType");
        if (resourceType == null || resourceType.isEmpty()) {
            response.setStatus(SlingHttpServletResponse.SC_BAD_REQUEST);
            response.getWriter().write("{\"error\": \"Missing resourceType parameter\"}");
            return;
        }
        
        List<UsageRecord> records = usageService.getUsageDetails(resourceType);
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        Gson gson = new GsonBuilder().create();
        response.getWriter().write(gson.toJson(records));
    }
}
