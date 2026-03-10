package com.componentauditor.models;

import java.util.List;

public class DetectedLibrary {
    private String libraryName;
    private String detectedVersion;
    private String latestVersion;
    private String licenseType;
    private String sourceFile;
    private String componentResourceType;
    private boolean outdated;
    private boolean licenseRisk;
    private List<CveRecord> cves;
    private String lastScanned;

    public String getLibraryName() {
        return libraryName;
    }

    public void setLibraryName(String libraryName) {
        this.libraryName = libraryName;
    }

    public String getDetectedVersion() {
        return detectedVersion;
    }

    public void setDetectedVersion(String detectedVersion) {
        this.detectedVersion = detectedVersion;
    }

    public String getLatestVersion() {
        return latestVersion;
    }

    public void setLatestVersion(String latestVersion) {
        this.latestVersion = latestVersion;
    }

    public String getLicenseType() {
        return licenseType;
    }

    public void setLicenseType(String licenseType) {
        this.licenseType = licenseType;
    }

    public String getSourceFile() {
        return sourceFile;
    }

    public void setSourceFile(String sourceFile) {
        this.sourceFile = sourceFile;
    }

    public String getComponentResourceType() {
        return componentResourceType;
    }

    public void setComponentResourceType(String componentResourceType) {
        this.componentResourceType = componentResourceType;
    }

    public boolean isOutdated() {
        return outdated;
    }

    public void setOutdated(boolean outdated) {
        this.outdated = outdated;
    }

    public boolean isLicenseRisk() {
        return licenseRisk;
    }

    public void setLicenseRisk(boolean licenseRisk) {
        this.licenseRisk = licenseRisk;
    }

    public List<CveRecord> getCves() {
        return cves;
    }

    public void setCves(List<CveRecord> cves) {
        this.cves = cves;
    }

    public String getLastScanned() {
        return lastScanned;
    }

    public void setLastScanned(String lastScanned) {
        this.lastScanned = lastScanned;
    }
}
