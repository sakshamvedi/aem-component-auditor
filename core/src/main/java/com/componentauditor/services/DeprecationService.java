package com.componentauditor.services;

import org.apache.sling.api.resource.LoginException;
import org.apache.sling.api.resource.ModifiableValueMap;
import org.apache.sling.api.resource.PersistenceException;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.apache.sling.api.resource.ResourceUtil;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;

@Component(service = DeprecationService.class, immediate = true)
public class DeprecationService {
    private static final Logger LOG = LoggerFactory.getLogger(DeprecationService.class);
    private static final String REGISTRY_PATH = "/var/component-auditor/deprecations";

    @Reference
    private ResourceResolverFactory resolverFactory;
    
    public void markDeprecated(String resourceType, String reason, String deprecatedBy) {
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            String sanitizedRT = resourceType.replace("/", "_");
            String nodePath = REGISTRY_PATH + "/" + sanitizedRT;
            
            Resource registryRoot = ResourceUtil.getOrCreateResource(resolver, REGISTRY_PATH, "sling:Folder", "sling:Folder", true);
            Resource node = resolver.getResource(nodePath);
            
            if (node == null) {
                Map<String, Object> props = new HashMap<>();
                props.put("jcr:primaryType", "nt:unstructured");
                props.put("resourceType", resourceType);
                props.put("deprecated", true);
                props.put("reason", reason);
                props.put("deprecatedBy", deprecatedBy);
                props.put("deprecatedDate", Calendar.getInstance());
                resolver.create(registryRoot, sanitizedRT, props);
            } else {
                ModifiableValueMap mvm = node.adaptTo(ModifiableValueMap.class);
                if (mvm != null) {
                    mvm.put("resourceType", resourceType);
                    mvm.put("deprecated", true);
                    mvm.put("reason", reason);
                    mvm.put("deprecatedBy", deprecatedBy);
                    mvm.put("deprecatedDate", Calendar.getInstance());
                }
            }
            resolver.commit();
            
            String editConfigPath = "/apps/" + resourceType + "/cq:editConfig/cq:listeners";
            Resource listeners = resolver.getResource(editConfigPath);
            if (listeners == null) {
                ResourceUtil.getOrCreateResource(resolver, editConfigPath, "cq:EditListenersConfig", "nt:unstructured", false);
                listeners = resolver.getResource(editConfigPath);
            }
            if (listeners != null) {
                ModifiableValueMap mvm = listeners.adaptTo(ModifiableValueMap.class);
                if (mvm != null) {
                    mvm.put("afteredit", "REFRESH_PAGE");
                }
            }
            resolver.commit();
            
        } catch (LoginException | PersistenceException e) {
            LOG.error("Error marking deprecation", e);
        }
    }
    
    public boolean isDeprecated(String resourceType) {
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            String sanitizedRT = resourceType.replace("/", "_");
            String nodePath = REGISTRY_PATH + "/" + sanitizedRT;
            return resolver.getResource(nodePath) != null;
        } catch (LoginException e) {
            LOG.error("Error checking deprecation", e);
        }
        return false;
    }
    
    public void removeDeprecation(String resourceType) {
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            String sanitizedRT = resourceType.replace("/", "_");
            String nodePath = REGISTRY_PATH + "/" + sanitizedRT;
            Resource node = resolver.getResource(nodePath);
            if (node != null) {
                resolver.delete(node);
                resolver.commit();
            }
        } catch (LoginException | PersistenceException e) {
            LOG.error("Error removing deprecation", e);
        }
    }
    
    public Map<String, String> getAllDeprecated() {
        Map<String, String> deprecated = new HashMap<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            Resource registryRoot = resolver.getResource(REGISTRY_PATH);
            if (registryRoot != null) {
                for (Resource child : registryRoot.getChildren()) {
                    ValueMap vm = child.getValueMap();
                    String reason = vm.get("reason", String.class);
                    String rt = vm.get("resourceType", String.class);
                    if (rt != null) {
                        deprecated.put(rt, reason);
                    }
                }
            }
        } catch (LoginException e) {
            LOG.error("Error getting deprecated components", e);
        }
        return deprecated;
    }
}
