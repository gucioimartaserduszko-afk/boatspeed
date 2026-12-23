package pl.boatspeed.mixin;

import pl.boatspeed.AutorynekClient;
import net.minecraft.client.gui.screen.ChatScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {
    @Shadow protected abstract void sendMessage(String chatText, boolean addToHistory);

    @Inject(method = "sendMessage", at = @At("HEAD"))
    private void boatspeed$logChat(String message, boolean addToHistory, CallbackInfo ci) {
        if (message == null || message.isBlank()) return;
        if (message.startsWith("/")) {
            AutorynekClient.log("COMMAND", message);
        } else {
            AutorynekClient.log("CHAT", message);
        }
    }
}
