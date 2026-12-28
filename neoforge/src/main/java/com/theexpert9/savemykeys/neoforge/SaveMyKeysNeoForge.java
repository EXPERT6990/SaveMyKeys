package com.theexpert9.savemykeys.neoforge;

import com.theexpert9.savemykeys.Constants;
import com.theexpert9.savemykeys.SaveMyKeysCommon;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = Constants.MOD_ID, dist = Dist.CLIENT)
public final class SaveMyKeysNeoForge {
    public SaveMyKeysNeoForge() {
        SaveMyKeysCommon.initClient();
    }
}
