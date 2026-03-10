package com.componentauditor.models;

public class CveRecord {
    private String cveId;
    private String description;
    private double cvssScore;
    private String severity;
    private String publishedDate;
    private String referenceUrl;
    private String affectedVersionRange;
    private String fixedInVersion;
    private String library;
    private String component;

    public String getCveId() {
        return cveId;
    }

    public String getLibrary() { return library; }
    public void setLibrary(String library) { this.library = library; }

    public String getComponent() { return component; }
    public void setComponent(String component) { this.component = component; }

    public void setCveId(String cveId) {
        this.cveId = cveId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public double getCvssScore() {
        return cvssScore;
    }

    public void setCvssScore(double cvssScore) {
        this.cvssScore = cvssScore;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getPublishedDate() {
        return publishedDate;
    }

    public void setPublishedDate(String publishedDate) {
        this.publishedDate = publishedDate;
    }

    public String getReferenceUrl() {
        return referenceUrl;
    }

    public void setReferenceUrl(String referenceUrl) {
        this.referenceUrl = referenceUrl;
    }

    public String getAffectedVersionRange() {
        return affectedVersionRange;
    }

    public void setAffectedVersionRange(String affectedVersionRange) {
        this.affectedVersionRange = affectedVersionRange;
    }

    public String getFixedInVersion() {
        return fixedInVersion;
    }

    public void setFixedInVersion(String fixedInVersion) {
        this.fixedInVersion = fixedInVersion;
    }
}
