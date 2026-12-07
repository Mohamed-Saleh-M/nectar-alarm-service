package com.nectar.alarm.rules;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiPredicate;

/**
 * Evaluates numeric thresholds against {@link RuleOperator} strategies without hard-coded rule branches.
 */
@Component
public class RuleConditionEvaluator {

    private static final double EPSILON = 1e-9;

    private final Map<RuleOperator, BiPredicate<Double, Double>> strategies;

    public RuleConditionEvaluator() {
        EnumMap<RuleOperator, BiPredicate<Double, Double>> map = new EnumMap<>(RuleOperator.class);
        map.put(RuleOperator.GT, (value, threshold) -> value > threshold);
        map.put(RuleOperator.GTE, (value, threshold) -> value >= threshold);
        map.put(RuleOperator.LT, (value, threshold) -> value < threshold);
        map.put(RuleOperator.LTE, (value, threshold) -> value <= threshold);
        map.put(RuleOperator.EQ, (value, threshold) -> Math.abs(value - threshold) < EPSILON);
        map.put(RuleOperator.NEQ, (value, threshold) -> Math.abs(value - threshold) >= EPSILON);
        this.strategies = Map.copyOf(map);
    }

    public boolean isBreached(AlarmRule rule, double readingValue) {
        BiPredicate<Double, Double> predicate = strategies.get(rule.getOperator());
        if (predicate == null) {
            throw new IllegalStateException("Unsupported rule operator: " + rule.getOperator());
        }
        return predicate.test(readingValue, rule.getThreshold());
    }
}
