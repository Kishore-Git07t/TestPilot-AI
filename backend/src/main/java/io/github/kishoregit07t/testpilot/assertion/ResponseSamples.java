package io.github.kishoregit07t.testpilot.assertion;

import io.github.kishoregit07t.testpilot.project.Projects.Project;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Service;

/** Compares synthetic input to a stored operation without creating a run or contacting a target. */
@Service
public class ResponseSamples {
    public static final int MAX_BYTES = 4096;

    public record Result(String source, ResponseCheck check) {}

    public Result check(Project project, int operation, int expected, int actual, byte[] sample) {
        var operations = project.contract().operations();
        if (operation < 0 || operation >= operations.size() || sample.length > MAX_BYTES
                || expected < 100 || expected > 599 || actual < 100 || actual > 599) {
            throw new IllegalArgumentException();
        }
        var op = operations.get(operation);
        if (!op.responses().containsKey(expected)) throw new IllegalArgumentException();
        try {
            String body = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(sample)).toString();
            return new Result(op.source(expected), ResponseCheck.evaluate(op, expected, actual, "application/json", body));
        } catch (CharacterCodingException invalid) {
            throw new IllegalArgumentException();
        }
    }
}
