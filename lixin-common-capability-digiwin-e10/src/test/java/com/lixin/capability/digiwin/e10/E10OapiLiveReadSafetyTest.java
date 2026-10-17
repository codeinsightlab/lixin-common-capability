package com.lixin.capability.digiwin.e10;

import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

/** Pure offline guard checks; never executes the live test or sends HTTP. */
class E10OapiLiveReadSafetyTest {
    @Test void redactsUntrustedExecutionMetadata() {
        assertEquals("WITHHELD", E10OapiLiveReadIT.safeCode("private diagnostic data"));
        assertEquals("WITHHELD", E10OapiLiveReadIT.safeCode("1234567890123456"));
        assertEquals("-1", E10OapiLiveReadIT.safeCode("-1"));
        assertEquals("EMPTY", E10OapiLiveReadIT.safeCode(""));
        assertEquals("MISSING", E10OapiLiveReadIT.safeCode(null));
    }
    @Test void rejectsDisabledEntryBeforeClientCreation() {
        assertThrows(AssertionError.class, () -> E10OapiLiveReadIT.configuredClient(new HashMap<>()));
    }

    @Test void rejectsMissingIdentityWithoutPrintingConfiguredValues() {
        Map<String, String> env = new HashMap<>();
        env.put("E10_IT_ENABLED", "true");
        env.put("E10_IT_ENDPOINT", E10OapiLiveReadIT.TARGET);
        AssertionError failure = assertThrows(AssertionError.class, () -> E10OapiLiveReadIT.configuredClient(env));
        assertEquals("Configuration: missing E10_IT_HOST_VER", failure.getMessage());
    }

    @Test void rejectsOtherEndpointsBeforeClientCreation() {
        Map<String, String> env = new HashMap<>();
        env.put("E10_IT_ENABLED", "true");
        env.put("E10_IT_ENDPOINT", "http://127.0.0.1:1/other");
        assertThrows(AssertionError.class, () -> E10OapiLiveReadIT.configuredClient(env));
    }

    @Test void fixesCandidateToOneSmallReadPage() {
        assertEquals(5, E10OapiLiveReadIT.candidateParameter().path("pageSize").intValue());
        assertEquals(1, E10OapiLiveReadIT.candidateParameter().path("pageNo").intValue());
        assertFalse(E10OapiLiveReadIT.candidateParameter().path("isGetSchema").booleanValue());
        assertFalse(E10OapiLiveReadIT.candidateParameter().path("isGetCount").booleanValue());
        assertEquals(0, E10OapiLiveReadIT.candidateParameter().path("conditions").size());
        assertEquals(0, E10OapiLiveReadIT.candidateParameter().path("orders").size());
        assertEquals("e10.oapi.picking.return.list.data.query.get", E10OapiLiveReadIT.SERVICE);
    }
}
