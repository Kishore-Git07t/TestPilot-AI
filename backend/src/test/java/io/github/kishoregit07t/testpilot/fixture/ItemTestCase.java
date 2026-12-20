package io.github.kishoregit07t.testpilot.fixture;

import java.util.List;

/** A manual GET /items/{id} scenario. Only the fixture supplies the destination. */
public record ItemTestCase(String caseId, String method, int itemId, int expectedStatus,
                           String contractReference) {
    private static final String RESPONSE = "contracts/items.yaml#/paths/~1items~1{id}/get/responses/";

    public static final List<ItemTestCase> CASES = List.of(
            new ItemTestCase("item-found", "GET", 1, 200, RESPONSE + "200"),
            new ItemTestCase("item-missing", "GET", 2, 404, RESPONSE + "404"));

    public ItemTestCase {
        if (caseId == null || caseId.isBlank()) {
            throw new IllegalArgumentException("A case ID is required");
        }
        if (!"GET".equals(method)) {
            throw new IllegalArgumentException("The items fixture supports only GET");
        }
        if (expectedStatus != 200 && expectedStatus != 404) {
            throw new IllegalArgumentException("Undocumented item response status");
        }
        if (!(RESPONSE + expectedStatus).equals(contractReference)) {
            throw new IllegalArgumentException("The case must cite the matching response in items.yaml");
        }
    }
}
