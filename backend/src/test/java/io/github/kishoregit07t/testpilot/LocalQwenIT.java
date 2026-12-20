package io.github.kishoregit07t.testpilot;

import io.github.kishoregit07t.testpilot.planning.LocalModel;
import io.github.kishoregit07t.testpilot.planning.Planner;
import io.github.kishoregit07t.testpilot.spec.ContractParser;
import io.github.kishoregit07t.testpilot.investigation.Investigator;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LocalQwenIT {
    @Test
    void investigatesARealFailure() throws IOException {
        var run = InvestigationTests.broken();
        var report = new Investigator(new LocalModel()).investigate(run, 1);
        assertEquals(2, report.evidence().size());
        assertFalse(report.hypothesis().isBlank());
        assertFalse(report.nextCheck().isBlank());
        assertEquals("FAIL", run.findings().getLast().verdict());
        System.out.println("Local model investigated two observations and preserved FAIL");
    }

    @Test
    void generatesGroundedCasesLocally() throws IOException {
        var op = new ContractParser().parse(PlanningTests.sample()).operations().getFirst();
        var scenarios = new Planner(new LocalModel()).plan(op, true);
        assertEquals(2, scenarios.size());
        assertTrue(scenarios.stream().allMatch(s -> s.review().isEmpty()), scenarios::toString);
        System.out.println("Local model generated both grounded scenarios");
    }
}
