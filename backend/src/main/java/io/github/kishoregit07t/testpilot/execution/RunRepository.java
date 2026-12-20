package io.github.kishoregit07t.testpilot.execution;

import java.util.List;
import java.util.UUID;

public interface RunRepository {
    void save(Run run);
    Run get(UUID project, UUID id);
    List<Run> list(UUID project);
}
