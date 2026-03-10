package com.componentauditor.services;

import com.componentauditor.models.UsageRecord;
import org.apache.sling.api.resource.LoginException;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.jcr.query.Query;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Component(service = ComponentUsageService.class, immediate = true)
public class ComponentUsageService {
    private static final Logger LOG = LoggerFactory.getLogger(ComponentUsageService.class);
    
    @Reference
    private ResourceResolverFactory resolverFactory;
    
    public Map<String, Integer> getUsageCounts() {
        Map<String, Integer> counts = new HashMap<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            String query = "SELECT * FROM [nt:base] AS node WHERE ISDESCENDANTNODE(node, '/content') AND node.[sling:resourceType] IS NOT NULL";
            Iterator<Resource> results = resolver.findResources(query, Query.JCR_SQL2);
            
            while (results.hasNext()) {
                Resource res = results.next();
                ValueMap properties = res.getValueMap();
                String resourceType = properties.get("sling:resourceType", String.class);
                if (resourceType != null) {
                    if (resourceType.startsWith("/apps/")) {
                        resourceType = resourceType.substring("/apps/".length());
                    }
                    counts.put(resourceType, counts.getOrDefault(resourceType, 0) + 1);
                }
            }
        } catch (LoginException e) {
            LOG.error("Could not obtain service resolver for usage counts", e);
        }
        
        return counts;
    }
    
    public List<UsageRecord> getUsageDetails(String targetResourceType) {
        List<UsageRecord> records = new ArrayList<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            String queryType = targetResourceType;
            if (queryType.startsWith("/apps/")) {
                queryType = queryType.substring("/apps/".length());
            }
            
            String query = "SELECT * FROM [nt:base] AS node WHERE ISDESCENDANTNODE(node, '/content') AND " +
                           "(node.[sling:resourceType] = '" + queryType + "' OR node.[sling:resourceType] = '/apps/" + queryType + "')";
                           
            Iterator<Resource> results = resolver.findResources(query, Query.JCR_SQL2);
            
            while (results.hasNext()) {
                Resource res = results.next();
                UsageRecord record = new UsageRecord();
                record.setComponentPath(res.getPath());
                record.setResourceType(targetResourceType);
                
                String path = res.getPath();
                int jcrContentIdx = path.indexOf("/jcr:content");
                if (jcrContentIdx != -1) {
                    record.setPagePath(path.substring(0, jcrContentIdx));
                } else {
                    record.setPagePath(path);
                }
                
                records.add(record);
            }
        } catch (LoginException e) {
            LOG.error("Could not obtain service resolver for usage details", e);
        }
        
        return records;
    }
}
