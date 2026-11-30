package peps.peps_back.dto;

/**
 * Data Transfer Object representing a single time-bucket data point
 * (hourly or daily) for interaction trend charts.
 *
 * @author Franco Valdebenito
 * @version 1.0
 */
public class DailyDataDTO {

    private String time;
    private int count;

    public DailyDataDTO() {
    }

    /**
     * Full constructor for a chart bucket entry.
     *
     * @param time  bucket label (e.g., {@code "10h"} or {@code "2026-11-30"})
     * @param count number of interactions recorded in this bucket
     */
    public DailyDataDTO(String time, int count) {
        this.time = time;
        this.count = count;
    }

    public String getTime() {
        return time;
    }

    public void setTime(String time) {
        this.time = time;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }
}