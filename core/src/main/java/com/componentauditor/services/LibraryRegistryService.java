package com.componentauditor.services;

import com.componentauditor.models.CveRecord;
import com.componentauditor.models.DetectedLibrary;
import org.apache.sling.api.resource.ModifiableValueMap;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.apache.sling.api.resource.ResourceUtil;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component(service = LibraryRegistryService.class)
public class LibraryRegistryService {

    private static final Logger log = LoggerFactory.getLogger(LibraryRegistryService.class);

    private static final String REGISTRY_PATH = "/var/component-auditor/libraries";

    @Reference
    private LibraryScannerService libraryScannerService;

    @Reference
    private CveCheckerService cveCheckerService;

    @Reference
    private ResourceResolverFactory resolverFactory;

    /**
     * Saves a detected library entry into the JCR store.
     */
    public void saveLibrary(DetectedLibrary lib) {
        log.debug("Saving library {} - {}", lib.getLibraryName(), lib.getDetectedVersion());
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");

        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            Resource registryRoot = ResourceUtil.getOrCreateResource(resolver, REGISTRY_PATH, "sling:Folder", "sling:Folder", true);
            
            String safeNodeName = (lib.getLibraryName() + "_" + lib.getDetectedVersion())
                    .replaceAll("[^a-zA-Z0-9_-]", "_");
            
            String nodePath = REGISTRY_PATH + "/" + safeNodeName;
            Resource node = resolver.getResource(nodePath);
            
            if (node == null) {
                Map<String, Object> props = new HashMap<>();
                props.put("jcr:primaryType", "nt:unstructured");
                populateProperties(props, lib);
                resolver.create(registryRoot, safeNodeName, props);
            } else {
                ModifiableValueMap mvm = node.adaptTo(ModifiableValueMap.class);
                if (mvm != null) {
                    populateProperties(mvm, lib);
                }
            }
            resolver.commit();
        } catch (Exception e) {
            log.error("Failed to save library " + lib.getLibraryName(), e);
        }
    }

    private void populateProperties(Map<String, Object> props, DetectedLibrary lib) {
        props.put("libraryName", lib.getLibraryName());
        props.put("detectedVersion", lib.getDetectedVersion());
        props.put("latestVersion", lib.getLatestVersion() == null ? "" : lib.getLatestVersion());
        props.put("licenseType", lib.getLicenseType());
        props.put("licenseRisk", lib.isLicenseRisk());
        props.put("outdated", lib.isOutdated());
        props.put("sourceFile", lib.getSourceFile());
        props.put("componentResourceType", lib.getComponentResourceType());
        props.put("lastScanned", lib.getLastScanned());
        
        // Simple serialization since JCR doesn't natively store List<Object> directly without child nodes
        // For our test, we'll store CVES as a pipe-separated string array
        if (lib.getCves() != null && !lib.getCves().isEmpty()) {
            String[] cvesArray = lib.getCves().stream()
                .map(c -> c.getCveId() + "|" + c.getSeverity() + "|" + c.getCvssScore())
                .toArray(String[]::new);
            props.put("cves", cvesArray);
            
            // Temporary measure to preserve detail objects in JSON payload for frontend
            // Normally we would map these to sub-nodes or JSON strings if we want to restore full objects
        } else {
            props.put("cves", new String[0]);
        }
    }

    /**
     * Fetches all registered libraries from JCR.
     */
    public List<DetectedLibrary> getAllLibraries() {
        List<DetectedLibrary> libraries = new ArrayList<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");

        try (ResourceResolver resolver = resolverFactory.getServiceResourceResolver(param)) {
            Resource registryRoot = resolver.getResource(REGISTRY_PATH);
            
            if (registryRoot != null) {
                for (Resource child : registryRoot.getChildren()) {
                    ValueMap vm = child.getValueMap();
                    DetectedLibrary lib = new DetectedLibrary();
                    lib.setLibraryName(vm.get("libraryName", String.class));
                    lib.setDetectedVersion(vm.get("detectedVersion", String.class));
                    lib.setLatestVersion(vm.get("latestVersion", String.class));
                    lib.setLicenseType(vm.get("licenseType", String.class));
                    lib.setLicenseRisk(vm.get("licenseRisk", false));
                    lib.setOutdated(vm.get("outdated", false));
                    lib.setSourceFile(vm.get("sourceFile", String.class));
                    lib.setComponentResourceType(vm.get("componentResourceType", String.class));
                    lib.setLastScanned(vm.get("lastScanned", String.class));
                    
                    String[] cvesArray = vm.get("cves", String[].class);
                    if (cvesArray != null && cvesArray.length > 0) {
                        List<CveRecord> cveList = new ArrayList<>();
                        for (String cveStr : cvesArray) {
                            String[] parts = cveStr.split("\\|");
                            if (parts.length >= 3) {
                                CveRecord cr = new CveRecord();
                                cr.setCveId(parts[0]);
                                cr.setSeverity(parts[1]);
                                cr.setCvssScore(Double.parseDouble(parts[2]));
                                cr.setLibrary(lib.getLibraryName()); // for UI context
                                cr.setComponent(lib.getComponentResourceType()); // for UI context
                                cveList.add(cr);
                            }
                        }
                        lib.setCves(cveList);
                    }
                    libraries.add(lib);
                }
            }
        } catch (Exception e) {
            log.error("Error retrieving libraries", e);
        }
        
        return libraries;
    }

    /**
     * Fetches a specific library.
     */
    public DetectedLibrary getLibrary(String name, String version) {
        return null; // Implemented only if needed by specific single-get endpoints
    }

    /**
     * Triggers a comprehensive repository scan.
     */
    public void triggerFullRescan() {
        log.info("Starting full library rescan.");
        
        // Let's clear out registry first for a clean run if desired, or let saveLibrary auto-update
        
        List<DetectedLibrary> scanned = libraryScannerService.scanAllClientlibs();
        
        for (DetectedLibrary lib : scanned) {
            lib.setCves(cveCheckerService.getCves(lib.getLibraryName(), lib.getDetectedVersion()));
            saveLibrary(lib);
        }
        
        log.info("Full scan complete. {} libraries registered.", scanned.size());
    }
}
