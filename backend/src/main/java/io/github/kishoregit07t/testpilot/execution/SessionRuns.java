package io.github.kishoregit07t.testpilot.execution;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.context.annotation.SessionScope;

@Component
@SessionScope
public class SessionRuns implements RunRepository {
    private final LinkedHashMap<UUID,Run> runs = new LinkedHashMap<>();

    public synchronized void save(Run run) {
        if (runs.size() >= 100) runs.pollFirstEntry();
        runs.put(run.id(), run);
    }

    public synchronized Run get(UUID project, UUID id) {
        var run = runs.get(id);
        if (run == null || !run.projectId().equals(project)) throw new NoSuchElementException();
        return run;
    }

    public synchronized List<Run> list(UUID project) {
        return runs.reversed().values().stream().filter(run -> run.projectId().equals(project)).toList();
    }
}
