package com.anxin.agent.support.spill;

import com.anxin.config.Config;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.time.Duration;

/**
 * 注册 spill GC 定时任务（间隔见 {@link Config#HTTP_SPILL_GC_INTERVAL_MINUTES}；覆盖 http + tool）。
 */
@Configuration
public class HttpSpillGcScheduleConfig implements SchedulingConfigurer {

    private final HttpSpillGcScheduler scheduler;

    public HttpSpillGcScheduleConfig(HttpSpillGcScheduler scheduler) {
        this.scheduler = scheduler;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar taskRegistrar) {
        long minutes = Math.max(1, Config.HTTP_SPILL_GC_INTERVAL_MINUTES);
        taskRegistrar.addFixedDelayTask(scheduler::scheduledGc, Duration.ofMinutes(minutes));
    }
}
