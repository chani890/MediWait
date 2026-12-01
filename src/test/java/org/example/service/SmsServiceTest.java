package org.example.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SmsServiceTest {

    private final SmsService service = new SmsService();

    @Test
    void simulationWorksWithoutProviderCredentials() {
        assertTrue(service.isSimulationMode());
        assertTrue(service.sendWaitingNotification("01000000000", "가상 환자"));
    }

    @Test
    void liveModeRequiresEveryProviderSetting() {
        ReflectionTestUtils.setField(service, "apiKey", "test-key");
        ReflectionTestUtils.setField(service, "apiSecret", "test-secret");
        ReflectionTestUtils.setField(service, "fromNumber", " ");

        assertFalse(service.setSimulationMode(false));
        assertTrue(service.isSimulationMode());

        ReflectionTestUtils.setField(service, "fromNumber", "01000000000");

        assertTrue(service.setSimulationMode(false));
        assertFalse(service.isSimulationMode());
        assertTrue(service.setSimulationMode(true));
        assertTrue(service.isSimulationMode());
    }
}
