package com.componentauditor.services;

import com.componentauditor.models.DetectedLibrary;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.apache.sling.api.resource.ValueMap;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component(service = LibraryScannerService.class)
public class LibraryScannerService {

    private static final Logger log = LoggerFactory.getLogger(LibraryScannerService.class);

    @Reference
    private ResourceResolverFactory resourceResolverFactory;

    // Known library signatures - Using List to maintain order so Lodash evaluates before Underscore
    private static final List<Map.Entry<String, Pattern>> LIBRARY_SIGNATURES = List.of(
        Map.entry("jQuery",          Pattern.compile("jQuery v(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("Slick",           Pattern.compile("(?i)slick(?:\\.min)?\\.js.{0,50}(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("Bootstrap",       Pattern.compile("(?i)Bootstrap v(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("Lodash",          Pattern.compile("(?i)lodash.{0,50}VERSION\\s*=\\s*['\"](\\d+\\.\\d+\\.\\d+)['\"]")),
        Map.entry("Underscore",      Pattern.compile("(?i)Underscore\\.js.{0,30}(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("Moment.js",       Pattern.compile("(?i)version\\s*:\\s*(\\d+\\.\\d+\\.\\d+).*moment")),
        Map.entry("React",           Pattern.compile("(?i)React v(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("AngularJS",       Pattern.compile("(?i)AngularJS v(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("Vue.js",          Pattern.compile("(?i)Vue\\.js v(\\d+\\.\\d+\\.\\d+)")),
        Map.entry("D3",              Pattern.compile("(?i)d3 v(\\d+\\.\\d+\\.\\d+)"))
    );

    /**
     * Scans all clientlibs under /apps for third-party scripts.
     */
    public List<DetectedLibrary> scanAllClientlibs() {
        List<DetectedLibrary> results = new ArrayList<>();
        Map<String, Object> param = new HashMap<>();
        param.put(ResourceResolverFactory.SUBSERVICE, "component-auditor-service");
        
        String scanDate = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ").format(new Date());

        try (ResourceResolver resolver = resourceResolverFactory.getServiceResourceResolver(param)) {
            String query = "SELECT * FROM [nt:file] AS s WHERE ISDESCENDANTNODE(s, '/apps') AND NAME(s) LIKE '%.js'";
            Iterator<Resource> resIterator = resolver.findResources(query, javax.jcr.query.Query.JCR_SQL2);
            
            while (resIterator.hasNext()) {
                Resource res = resIterator.next();
                Resource jcrContent = res.getChild("jcr:content");
                if (jcrContent != null) {
                    InputStream is = jcrContent.adaptTo(InputStream.class);
                    if (is != null) {
                        byte[] buffer = new byte[1000]; // Read first 1000 chars
                        int bytesRead = is.read(buffer);
                        if (bytesRead > 0) {
                            String headerContent = new String(buffer, 0, bytesRead, StandardCharsets.UTF_8);
                            
                            for (Map.Entry<String, Pattern> entry : LIBRARY_SIGNATURES) {
                                Matcher m = entry.getValue().matcher(headerContent);
                                if (m.find()) {
                                    DetectedLibrary lib = new DetectedLibrary();
                                    lib.setLibraryName(entry.getKey());
                                    lib.setDetectedVersion(m.group(1));
                                    lib.setLicenseType(detectLicense(headerContent));
                                    lib.setLicenseRisk(isLicenseRisk(lib.getLicenseType()));
                                    lib.setSourceFile(res.getPath());
                                    lib.setComponentResourceType(resolveComponentFromClientlib(res));
                                    lib.setLastScanned(scanDate);
                                    results.add(lib);
                                    break;
                                }
                            }
                        }
                        is.close();
                    }
                }
            }
        } catch (Exception e) {
            log.error("Error scanning clientlibs", e);
        }
        
        log.info("Finished scanning clientlibs. Found {} libraries.", results.size());
        return results;
    }

    /**
     * Resolves the component resource type from a given clientlib path.
     */
    public String resolveComponentFromClientlib(Resource res) {
        Resource parent = res.getParent();
        while (parent != null && !parent.getPath().equals("/")) {
            ValueMap vm = parent.getValueMap();
            if ("cq:Component".equals(vm.get("jcr:primaryType", String.class))) {
                return parent.getPath().replace("/apps/", "");
            }
            parent = parent.getParent();
        }
        return "Unknown Component";
    }

    /**
     * Detects common licenses from file contents.
     */
    public String detectLicense(String fileContent) {
        if (fileContent == null) return "Unknown";
        
        String contentUpper = fileContent.toUpperCase();
        if (contentUpper.contains("MIT LICENSE") || contentUpper.contains("MIT")) return "MIT";
        if (contentUpper.contains("APACHE-2.0") || contentUpper.contains("APACHE LICENSE")) return "Apache-2.0";
        if (contentUpper.contains("GPL-2.0") || contentUpper.contains("GNU GENERAL PUBLIC LICENSE")) return "GPL-2.0";
        
        return "Unknown";
    }

    private boolean isLicenseRisk(String license) {
        return "GPL-2.0".equals(license) || "AGPL".equals(license);
    }
}
