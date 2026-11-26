package com.gdsemr.dexa.core.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Result of evaluating Denosumab administration interval and DXA follow-up requirements.
 */
public class DenosumabEvaluationResult {
    private LocalDate lastAdministrationDate;
    private LocalDate nextEligibleAdministrationDate; // last + 180 days
    private Long daysSinceLastAdministration;
    private boolean eligibleForAdministration;
    private boolean earlyAdministrationRisk; // if < 180 days

    private LocalDate lastDxaDate;
    private LocalDate nextEligibleDxaFollowUpDate; // lastDxa + 365 days AND lastAdmin + 180 days
    private Long daysSinceLastDxa;
    private boolean eligibleForFollowUpDxa;
    private boolean earlyDxaRisk;

    private List<String> alerts = new ArrayList<>();
    private String timelineSummary;

    public DenosumabEvaluationResult() {
    }

    public LocalDate getLastAdministrationDate() {
        return lastAdministrationDate;
    }

    public void setLastAdministrationDate(LocalDate lastAdministrationDate) {
        this.lastAdministrationDate = lastAdministrationDate;
    }

    public LocalDate getNextEligibleAdministrationDate() {
        return nextEligibleAdministrationDate;
    }

    public void setNextEligibleAdministrationDate(LocalDate nextEligibleAdministrationDate) {
        this.nextEligibleAdministrationDate = nextEligibleAdministrationDate;
    }

    public Long getDaysSinceLastAdministration() {
        return daysSinceLastAdministration;
    }

    public void setDaysSinceLastAdministration(Long daysSinceLastAdministration) {
        this.daysSinceLastAdministration = daysSinceLastAdministration;
    }

    public boolean isEligibleForAdministration() {
        return eligibleForAdministration;
    }

    public void setEligibleForAdministration(boolean eligibleForAdministration) {
        this.eligibleForAdministration = eligibleForAdministration;
    }

    public boolean isEarlyAdministrationRisk() {
        return earlyAdministrationRisk;
    }

    public void setEarlyAdministrationRisk(boolean earlyAdministrationRisk) {
        this.earlyAdministrationRisk = earlyAdministrationRisk;
    }

    public LocalDate getLastDxaDate() {
        return lastDxaDate;
    }

    public void setLastDxaDate(LocalDate lastDxaDate) {
        this.lastDxaDate = lastDxaDate;
    }

    public LocalDate getNextEligibleDxaFollowUpDate() {
        return nextEligibleDxaFollowUpDate;
    }

    public void setNextEligibleDxaFollowUpDate(LocalDate nextEligibleDxaFollowUpDate) {
        this.nextEligibleDxaFollowUpDate = nextEligibleDxaFollowUpDate;
    }

    public Long getDaysSinceLastDxa() {
        return daysSinceLastDxa;
    }

    public void setDaysSinceLastDxa(Long daysSinceLastDxa) {
        this.daysSinceLastDxa = daysSinceLastDxa;
    }

    public boolean isEligibleForFollowUpDxa() {
        return eligibleForFollowUpDxa;
    }

    public void setEligibleForFollowUpDxa(boolean eligibleForFollowUpDxa) {
        this.eligibleForFollowUpDxa = eligibleForFollowUpDxa;
    }

    public boolean isEarlyDxaRisk() {
        return earlyDxaRisk;
    }

    public void setEarlyDxaRisk(boolean earlyDxaRisk) {
        this.earlyDxaRisk = earlyDxaRisk;
    }

    public List<String> getAlerts() {
        return alerts;
    }

    public void setAlerts(List<String> alerts) {
        this.alerts = alerts != null ? alerts : new ArrayList<>();
    }

    public void addAlert(String alert) {
        if (this.alerts == null) {
            this.alerts = new ArrayList<>();
        }
        this.alerts.add(alert);
    }

    public String getTimelineSummary() {
        return timelineSummary;
    }

    public void setTimelineSummary(String timelineSummary) {
        this.timelineSummary = timelineSummary;
    }
}
