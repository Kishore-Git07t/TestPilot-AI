package io.github.kishoregit07t.testpilot.execution;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import io.github.kishoregit07t.testpilot.planning.Planner.Scenario;

public record Run(UUID id, UUID projectId, Instant started, String target, int operation, List<Finding> findings) {
    public record Finding(Scenario scenario, Integer actual, String contentType, String body,
                          long micros, String schema, String verdict, String reason) {}
}
