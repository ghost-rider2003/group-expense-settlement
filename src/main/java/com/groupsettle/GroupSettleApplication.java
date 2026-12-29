package com.groupsettle;

import com.groupsettle.engine.service.TripEngine;
import com.groupsettle.engine.split.EqualSplitStrategy;
import com.groupsettle.engine.split.ExactSplitStrategy;
import com.groupsettle.engine.split.PercentageSplitStrategy;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class GroupSettleApplication {

    public static void main(String[] args) {
        SpringApplication.run(GroupSettleApplication.class, args);
    }

    @Bean
    public TripEngine tripEngine() {
        return new TripEngine();
    }

    @Bean
    public EqualSplitStrategy equalSplitStrategy() {
        return new EqualSplitStrategy();
    }

    @Bean
    public ExactSplitStrategy exactSplitStrategy() {
        return new ExactSplitStrategy();
    }

    @Bean
    public PercentageSplitStrategy percentageSplitStrategy() {
        return new PercentageSplitStrategy();
    }
}
