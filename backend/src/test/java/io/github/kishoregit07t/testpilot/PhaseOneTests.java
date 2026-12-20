package io.github.kishoregit07t.testpilot;

import java.io.IOException;

import io.github.kishoregit07t.testpilot.assertion.StatusCheck;
import io.github.kishoregit07t.testpilot.fixture.FixtureRunner;
import io.github.kishoregit07t.testpilot.fixture.ItemTestCase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PhaseOneTests {
    @Test
    void bothContractCasesPassAgainstTheLocalFixture() throws IOException, InterruptedException {
        try (var runner = new FixtureRunner()) {
            for (var testCase : ItemTestCase.CASES) {
                var check = new StatusCheck(runner.execute(testCase));
                var actual = check.actualStatus();
                System.out.printf("%s expected=%d actual=%s verdict=%s%n",
                        testCase.caseId(), check.expectedStatus(),
                        actual.isPresent() ? actual.getAsInt() : "unavailable", check.verdict());

                assertEquals(StatusCheck.Verdict.PASS, check.verdict(), testCase.caseId());
                assertEquals(testCase.expectedStatus(), actual.orElseThrow());
            }
        }
    }
}
