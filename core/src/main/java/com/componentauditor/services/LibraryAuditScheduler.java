package com.componentauditor.services;

import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Component(service = Runnable.class,
           property = {
               "scheduler.expression=0 0 2 * * ?",  // 2AM daily
               "scheduler.concurrent=false"
           })
public class LibraryAuditScheduler implements Runnable {

    private static final Logger log = LoggerFactory.getLogger(LibraryAuditScheduler.class);

    @Reference
    private LibraryRegistryService libraryRegistryService;

    @Override
    public void run() {
        log.info("Running scheduled Library Audit at 2 AM...");
        // triggers full rescan + CVE lookup
        // results written to JCR for instant UI load next morning
        if (libraryRegistryService != null) {
            libraryRegistryService.triggerFullRescan();
        } else {
            log.error("LibraryRegistryService is null, cannot run audit.");
        }
    }
}
