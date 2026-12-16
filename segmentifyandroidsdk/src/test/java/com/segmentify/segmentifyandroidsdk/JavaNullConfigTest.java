package com.segmentify.segmentifyandroidsdk;

import android.content.ContextWrapper;

import org.junit.After;
import org.junit.Test;

import static org.junit.Assert.assertNull;

/**
 * CON-6548 review: config() and setConfig() take String?, so a Java caller passing
 * null gets the "Api is not initialized" log instead of a NullPointerException,
 * and nothing is stored. Written in Java so the calls compile the way a Java app's do.
 */
public class JavaNullConfigTest {

    @After
    public void reset() {
        SegmentifyManager.INSTANCE.setConfigModel(new com.segmentify.segmentifyandroidsdk.model.ConfigModel());
    }

    @Test
    public void configWithNullValuesDoesNotThrow() {
        SegmentifyManager.INSTANCE.config(new ContextWrapper(null), null, null, null);
        SegmentifyManager.INSTANCE.config(new ContextWrapper(null), null, "https://example.test", "example.test");

        assertNull(SegmentifyManager.INSTANCE.getConfigModel().getApiKey());
    }

    @Test
    public void setConfigWithNullValuesDoesNotThrow() {
        SegmentifyManager.INSTANCE.setConfig(null, null, null);
        SegmentifyManager.INSTANCE.setConfig(null, "https://example.test", "example.test");
        SegmentifyManager.INSTANCE.setConfig("key-1", null, "example.test");

        assertNull(SegmentifyManager.INSTANCE.getConfigModel().getApiKey());
    }
}
