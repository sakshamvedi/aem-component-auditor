package com.componentauditor.services;

import com.componentauditor.models.ComponentInfo;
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
import java.util.Calendar;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

@Component(service = ComponentRegistryService.class, immediate = true)
public class ComponentRegistryService {
    private static final Logger LOG = LoggerFactory.getLogger(ComponentRegistryService.class);
    
    @Reference
    private ResourceResolverFactory resolverFactory;
    
    public List<ComponentInfo> getAllComponents() {
        LOG.info("Starting ComponentRegistryService.getAllComponents()...");
        List<ComponentInfo> components = new ArrayList<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            LOG.info("Successfully obtained ServiceResourceResolver for component-auditor-service.");
            String query = "SELECT * FROM [cq:Component] AS comp WHERE ISDESCENDANTNODE(comp, '/apps')";
            Iterator<Resource> results = resolver.findResources(query, Query.JCR_SQL2);
            
            int count = 0;
            while (results.hasNext()) {
                count++;
                Resource res = results.next();
                
                ComponentInfo info = new ComponentInfo();
                String path = res.getPath();
                if (path.startsWith("/apps/")) {
                    path = path.substring(6);
                }
                
                ValueMap properties = res.getValueMap();
                info.setResourceType(path);
                info.setGroup(properties.get("componentGroup", "Hidden"));
                info.setTitle(properties.get("jcr:title", res.getName()));
                info.setLastModified(properties.get("jcr:lastModified", Calendar.class));
                
                components.add(info);
            }
            LOG.info("Completed component search. Found {} total components.", count);
        } catch (LoginException e) {
            LOG.error("Could not obtain service resolver for component auditing", e);
        } catch (Exception ex) {
            LOG.error("Unexpected error occurred while fetching components", ex);
        }
        
        return components;
    }
}
