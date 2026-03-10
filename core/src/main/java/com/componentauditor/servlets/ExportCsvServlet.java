package com.componentauditor.servlets;

import com.componentauditor.models.ComponentInfo;
import com.componentauditor.services.ComponentRegistryService;
import com.componentauditor.services.ComponentUsageService;
import com.componentauditor.services.DeprecationService;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import javax.servlet.Servlet;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.List;
import java.util.Map;

@Component(service = Servlet.class, property = {
        "sling.servlet.paths=/bin/component-auditor/export",
        "sling.servlet.methods=GET"
})
public class ExportCsvServlet extends SlingSafeMethodsServlet {
    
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
        
        response.setContentType("text/csv");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"component-audit.csv\"");
        
        StringBuilder csv = new StringBuilder();
        csv.append("ResourceType,Group,Title,UsageCount,Deprecated,LastModified\n");
        
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ");
        
        for (ComponentInfo info : components) {
            String rt = info.getResourceType();
            info.setUsageCount(usageCounts.getOrDefault(rt, 0));
            info.setDeprecated(deprecations.containsKey(rt));
            
            csv.append(escapeCsv(rt)).append(",");
            csv.append(escapeCsv(info.getGroup())).append(",");
            csv.append(escapeCsv(info.getTitle())).append(",");
            csv.append(info.getUsageCount()).append(",");
            csv.append(info.isDeprecated()).append(",");
            
            if (info.getLastModified() != null) {
                csv.append(sdf.format(info.getLastModified().getTime()));
            } else {
                csv.append("");
            }
            csv.append("\n");
        }
        
        response.getWriter().write(csv.toString());
    }
    
    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
