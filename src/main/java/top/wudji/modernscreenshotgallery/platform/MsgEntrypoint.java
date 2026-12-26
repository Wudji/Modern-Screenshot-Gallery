package top.wudji.modernscreenshotgallery.platform;

import top.wudji.modernscreenshotgallery.ModernScreenshotGallery;
//? if fabric {
import net.fabricmc.api.ClientModInitializer;

public class MsgEntrypoint implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ModernScreenshotGallery.initClient();
    }
}
//?} else if neoforge {
/*import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = ModernScreenshotGallery.MOD_ID, dist = Dist.CLIENT)
public class MsgEntrypoint {
    public MsgEntrypoint() {
        ModernScreenshotGallery.initClient();
    }
}
*///?}
