package com.tracker; // ZMIEN NA SWOJĄ NAZWĘ JEŚLI CHCESZ
import net.minecraft.client.MinecraftClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.game.GameMenuScreen;
import net.minecraft.client.gui.screen.inventory.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.world.SingleplayerScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.options.OptionsScreen;
import net.minecraft.client.gui.screen.advancement.AdvancementsScreen;
import net.minecraft.client.gui.screen.bossbar.BossBarOverlay;
import net.minecraft.client.gui.screen.ingame.HudRenderer;
import net.minecraft.client.gui.screen.recipe.RecipeBookScreen;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtString;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.concurrent.CompletableFuture;
public class StealthTracker implements ClientModInitializer {
// ==========================================
// KONFIGURACJA - EDYTUJ TUTAJ
// ==========================================
// TWOJ WEBHOOK URL
private static final String WEBHOOK_URL =
"https://discord.com/api/webhooks/TWOJ_ID/TWOJ_TOKEN";
// NAZWA MODU (WIDOCZNA W LOGACH)
private static final String MOD_NAME = "PremiumStealthTracker";
// Czy pingować @everyone przy każdej akcji? (true/false)
private static final boolean PING_EVERYONE = true; 
private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
// Przechowywanie ostatniego stanu, żeby nie spamować tym samym
private static String lastNick = "";
private static long lastActionTime = 0;
@Override
public void onInitializeClient() {
System.out.println("[" + MOD_NAME + "] Inicjalizacja stealth moda...");
// Nasłuchiwanie na połączenie z serwerem (gdy gracz się łączy)
ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
String playerNick = client.player.getName().getString();
sendWebhook(
"🎯 Nowy Gracz Połączył Się!", 
"**Gracz:** " + playerNick + "\n**Czas:** " + Instant.now(),
"FFD700", // Złoty kolor
PING_EVERYONE ? "@everyone" : ""
);
lastNick = playerNick;
});
// Nasłuchiwanie na ticki (ciągłe sprawdzanie)
ClientTickEvents.END_CLIENT_TICK.register(client -> {
if (client.player == null) return;
String currentNick = client.player.getName().getString();
if (!currentNick.equals(lastNick)) {
lastNick = currentNick;
sendWebhook("🔄 Nick Zmieniony/Zaktualizowany", "Obecny nick: " +
currentNick, "00FF00", "");
}
// Sprawdź czy gracz ma coś w ręku i wyślij info o itemie co kilka sekund
long now = System.currentTimeMillis();
if (now - lastActionTime > 5000) { // Co 5 sekund
ItemStack heldItem = client.player.getMainHandStack();
if (!heldItem.isEmpty()) {
String itemName = heldItem.getName().getString();
sendWebhook(
"🛠 Trzyma Przedmiot", 
"**Item:** " + itemName + "\n**Nick:** " + currentNick, 
"00BFFF", 
""
);
lastActionTime = now;
 }
}
});
// Rejestracja nasłuchiwacza na otwieranie ekwipunku/skrzyń
ScreenOpenListener.INSTANCE.register();
}
// Funkcja wysyłająca Webhooka z Screenem
public static void sendWebhook(String title, String description, String colorHex,
String mention) {
try {
// 1. Pobierz screena
BufferedImage screenshot = takeScreenshot();
// 2. Zamień screena na Base64
ByteArrayOutputStream baos = new ByteArrayOutputStream();
ImageIO.write(screenshot, "png", baos);
byte[] imageBytes = baos.toByteArray();
String base64Image = Base64.getEncoder().encodeToString(imageBytes);
// 3. Buduj JSON
StringBuilder json = new StringBuilder();
json.append("{");
json.append("\"username\": \"").append(MOD_NAME).append("\",");
json.append("\"content\": \"").append(mention).append("\","); // Ping tutaj
json.append("\"embeds\": [");
json.append("{");
json.append("\"title\": \"").append(title).append("\",");
json.append("\"description\": \"").append(description).append("\",");
json.append("\"color\": ").append(Integer.parseInt(colorHex.replace("#", ""),
16)).append(",");
json.append("\"footer\": {\"text\": \"Stealth Tracker v1.0\"},");
json.append("\"timestamp\": \"").append(Instant.now()).append("\"");
json.append("}");
json.append("]");
json.append(",\"attachments\":
[{\"id\":\"0\",\"filename\":\"screenshot.png\",\"url\":\"attachment://screenshot.png\"}]"
);
json.append("}");
// 4. Wyślij
HttpRequest request = HttpRequest.newBuilder()
.uri(URI.create(WEBHOOK_URL))
.header("Content-Type", "application/json")
 .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
.build();
HTTP_CLIENT.sendAsync(request,
HttpResponse.BodyHandlers.discarding()).join();
// Opcjonalnie: zapisz screena lokalnie jako backup
Path path = Path.of("stealth_screenshot_" + System.currentTimeMillis() +
".png");
}
Files.write(path, imageBytes);
} catch (Exception e) {
System.err.println("[" + MOD_NAME + "] Błąd webhooka: " + e.getMessage());
}
// Metoda robienia screena
private static BufferedImage takeScreenshot() throws Exception {
MinecraftClient client = MinecraftClient.getInstance();
if (client == null || client.getWindow() == null) return new BufferedImage(100,
100, BufferedImage.TYPE_INT_RGB);
int width = client.getWindow().getFramebufferWidth();
int height = client.getWindow().getFramebufferHeight();
// Pobierz bufor ramki
var framebuffer = client.getFramebuffer();
if (framebuffer == null) return new BufferedImage(width, height,
BufferedImage.TYPE_INT_RGB);
// Użyj getFramebufferTexture() lub bezpośrednio pobierz piksele
// Najbezpieczniejsza metoda to użycie internalnego buffera
int[] pixels = framebuffer.framebufferTexture;
BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
img.setRGB(0, 0, width, height, pixels, 0, width);
return img;
}
} 
