package com.theexpert9.savemykeys.fabric;

import com.theexpert9.savemykeys.SaveMyKeysCommon;
import net.fabricmc.api.ClientModInitializer;

public final class SaveMyKeysFabric implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        SaveMyKeysCommon.initClient();
    }
}
