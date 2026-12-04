package peps.peps_back.dto;

/**
 * Data Transfer Object carrying summary KPI metrics for the Angular
 * dashboard view.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class DashboardStatsDTO {

    private int totalInteractions;
    private int activeModules;
    private String lastInteraction;

    public DashboardStatsDTO() {
    }

    /**
     * Full constructor for dashboard summary metrics.
     *
     * @param totalInteractions total count of interactions in the selected scope/period
     * @param activeModules     count of active IoT modules in the selected scope
     * @param lastInteraction   formatted timestamp of the latest interaction, or fallback label
     */
    public DashboardStatsDTO(int totalInteractions, int activeModules, String lastInteraction) {
        this.totalInteractions = totalInteractions;
        this.activeModules = activeModules;
        this.lastInteraction = lastInteraction;
    }

    public int getTotalInteractions() {
        return totalInteractions;
    }

    public void setTotalInteractions(int totalInteractions) {
        this.totalInteractions = totalInteractions;
    }

    public int getActiveModules() {
        return activeModules;
    }

    public void setActiveModules(int activeModules) {
        this.activeModules = activeModules;
    }

    public String getLastInteraction() {
        return lastInteraction;
    }

    public void setLastInteraction(String lastInteraction) {
        this.lastInteraction = lastInteraction;
    }
}