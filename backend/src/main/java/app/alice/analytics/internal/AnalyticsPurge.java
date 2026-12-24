package app.alice.analytics.internal;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import app.alice.common.Purge;
import app.alice.config.ConfigFiles;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Old usage events become counts per day, without the people behind them. */
@Component
class AnalyticsPurge implements Purge {

    private final AnalyticsEvents events;
    private final int minimumGroupSize;

    AnalyticsPurge(AnalyticsEvents events, ConfigFiles configFiles) {
        this.events = events;
        this.minimumGroupSize = configFiles.load("analytics.yaml", AnalyticsFile.class).reports().minimumGroupSize();
    }

    @Override
    public String table() {
        return "analytics_event";
    }

    @Override
    @Transactional
    public void purgeBefore(Instant limit) {
        events.condenseBefore(LocalDate.ofInstant(limit, ZoneOffset.UTC), minimumGroupSize);
    }
}
