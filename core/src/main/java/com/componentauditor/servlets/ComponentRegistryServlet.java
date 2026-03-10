package com.componentauditor.servlets;

import com.componentauditor.models.ComponentInfo;
import com.componentauditor.services.ComponentRegistryService;
import com.componentauditor.services.ComponentUsageService;
import com.componentauditor.services.DeprecationService;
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
import java.util.Map;

@Component(service = Servlet.class, property = {
        "sling.servlet.paths=/bin/component-auditor/registry",
        "sling.servlet.methods=GET"
})
public class ComponentRegistryServlet extends SlingSafeMethodsServlet {
    
    @Reference
    private ComponentRegistryService registryService;
    
    @Reference
    private ComponentUsageService usageService;
    
    @Reference
    private DeprecationService deprecationService;
    
    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response) throws IOException {
        List<ComponentInfo> components = registryService.getAllComponents();
        Map<String, Integer> usageCounts = usageService.getUsageCounts();
        Map<String, String> deprecations = deprecationService.getAllDeprecated();
        
        for (ComponentInfo info : components) {
            String rt = info.getResourceType();
            info.setUsageCount(usageCounts.getOrDefault(rt, 0));
            info.setDeprecated(deprecations.containsKey(rt));
        }
        
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        
        Gson gson = new GsonBuilder().create();
        response.getWriter().write(gson.toJson(components));
    }
}
