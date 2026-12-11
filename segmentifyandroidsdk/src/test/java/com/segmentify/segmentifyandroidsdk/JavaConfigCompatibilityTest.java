package com.segmentify.segmentifyandroidsdk;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;

/**
 * CON-6548: Java apps may pass null to config() / setConfig(). The SDK must
 * log and ignore the call instead of throwing a NullPointerException, and must
 * keep the configuration it had.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class JavaConfigCompatibilityTest {

    private String apiKey;
    private String dataCenterUrl;
    private String subDomain;

    @Before
    public void rememberConfig() {
        apiKey = SegmentifyManager.INSTANCE.getConfigModel().getApiKey();
        dataCenterUrl = SegmentifyManager.INSTANCE.getConfigModel().getDataCenterUrl();
        subDomain = SegmentifyManager.INSTANCE.getConfigModel().getSubDomain();
    }

    @After
    public void configIsUnchanged() {
        assertEquals(apiKey, SegmentifyManager.INSTANCE.getConfigModel().getApiKey());
        assertEquals(dataCenterUrl, SegmentifyManager.INSTANCE.getConfigModel().getDataCenterUrl());
        assertEquals(subDomain, SegmentifyManager.INSTANCE.getConfigModel().getSubDomain());
    }

    @Test
    public void configWithNullValuesIsIgnored() {
        SegmentifyManager.INSTANCE.config(RuntimeEnvironment.getApplication(), null, "https://dc.example.com", "example.com");
        SegmentifyManager.INSTANCE.config(RuntimeEnvironment.getApplication(), "made-up-key", null, "example.com");
        SegmentifyManager.INSTANCE.config(RuntimeEnvironment.getApplication(), "made-up-key", "https://dc.example.com", null);
    }

    @Test
    public void setConfigWithNullOrBlankValuesIsIgnored() {
        SegmentifyManager.INSTANCE.setConfig(null, "https://dc.example.com", "example.com");
        SegmentifyManager.INSTANCE.setConfig("made-up-key", null, "example.com");
        SegmentifyManager.INSTANCE.setConfig("made-up-key", "https://dc.example.com", null);
        SegmentifyManager.INSTANCE.setConfig(" ", "https://dc.example.com", "example.com");
    }
}
