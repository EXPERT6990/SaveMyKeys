package com.theexpert9.savemykeys;

import com.theexpert9.savemykeys.core.KeyUsageStats;
import com.theexpert9.savemykeys.platform.Services;

public final class SaveMyKeysCommon {
    private SaveMyKeysCommon() {
    }

    public static void initClient() {
        KeyUsageStats.load();
        Constants.LOG.info("{} initialized on {} (dev={})",
                Constants.MOD_NAME,
                Services.PLATFORM.getPlatformName(),
                Services.PLATFORM.isDevelopmentEnvironment());
    }
}
