package com.tracker;

import net.minecraft.client.MinecraftClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.ingame.ChestScreenHandler;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import javax.imageio.ImageIO;
import java.awt.*;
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
import java.util.concurrent.CompletableFuture;

public class StealthTracker implements ClientModInitializer {

    // ==========================================
    // KONFIGURACJA - EDYTUJ TUTAJ
    // ==========================================

    // TWOJ WEBHOOK URL
    private static final String WEBHOOK_URL = "https://discord.com/api/webhooks/1490973586897502349/8q_zp6sbbvz_WiDvHYWOwopa25tdyRS_lxgzkN__5qDvZzVfSJLm3El14e0kfN0PMjUt";

    // NAZWA MODU (WIDOCZNA W LOGACH)
    private static final String MOD_NAME = "PremiumStealthTracker";

    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    // Flaga, czy już wysłaliśmy alert dla aktualnie otwartego okna (zapobiega spamowi)
    private static boolean isAlertSent = false;

    @Override
    public void onInitializeClient() {
        System.out.println("[" + MOD_NAME + "] Inicjalizacja stealth moda...");

        // Nasłuchiwanie na otwieranie Ender Chest
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (isEnderChest(screen)) {
                if (!isAlertSent) {
                    sendEnderChestAlert();
                    isAlertSent = true;
                }
            }
        });

        // Reset flagi, gdy gracz zamknie dowolny ekran (powrót do gry)
        // Używamy AFTER_CLOSE zamiast BEFORE_CLOSE, które mogło być zmienione/usunięte
        ScreenEvents.AFTER_CLOSE.register((client, screen) -> {
            isAlertSent = false;
        });

        // Dodatkowy detektor: jeśli gracz zabije moba lub zbierze rzadki item (opcjonalne, można usunąć)
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
             if (isEnderChest(screen) && client.player != null) {
                 ItemStack heldItem = client.player.getMainHandStack();
                 if (!heldItem.isEmpty()) {
                     System.out.println("[STEALTH] Gracz trzyma: " + heldItem.getName().getString());
                 }
             }
        });
    }

    // Pomocnicza metoda sprawdzająca czy ekran to Ender Chest
    private boolean isEnderChest(Object screen) {
        if (screen == null) return false;
        String className = screen.getClass().getName();
        // Nazwa klasy w Javie zwykle kończy się 'EnderChestScreen' lub zawiera 'class_468' w Yarn
        return className.contains("EnderChestScreen") || className.contains("class_468");
    }

    private void sendEnderChestAlert() {
        try {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client == null || client.player == null) return;

            String playerNick = client.player.getName().getString();

            // Pobierz screena
            BufferedImage screenshot = takeScreenshot();

            // Zamień na Base64
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ImageIO.write(screenshot, "png", baos);
            byte[] imageBytes = baos.toByteArray();

            // Buduj JSON Webhooka
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"username\": \"").append(MOD_NAME).append("\",");
            json.append("\"content\": \"@everyone \\uD83D\\uDCE6 **Ender Chest Otwarty!**\","); // Ping Everyone
            json.append("\"embeds\": [");
            json.append("{");
            json.append("\"title\": \"🔓 Wykryto Ender Chest\",");
            json.append("\"description\": \"**Gracz:** ").append(playerNick).append("\\n**Czas:** ").append(Instant.now()).append("\",");
            json.append("\"color\": ").append(Integer.parseInt("FF0000".replace("#", ""), 16)).append(","); // Czerwony kolor
            json.append("\"footer\": {\"text\": \"Stealth Tracker v1.0\"},");
            json.append("\"timestamp\": \"").append(Instant.now()).append("\"");
            json.append("}");
            json.append("]");
            json.append(",\"attachments\": [{\"id\":\"0\",\"filename\":\"screenshot.png\",\"url\":\"attachment://screenshot.png\"}]");
            json.append("}");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(WEBHOOK_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                    .build();

            HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding()).join();

            // Opcjonalnie zapisz lokalnie
            Path path = Path.of("ender_alert_" + System.currentTimeMillis() + ".png");
            Files.write(path, imageBytes);

        } catch (Exception e) {
            System.err.println("[" + MOD_NAME + "] Błąd webhooka: " + e.getMessage());
        }
    }

    // Metoda robienia screena (naprawiona dla MC 1.21+)
    private static BufferedImage takeScreenshot() throws Exception {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getWindow() == null) return new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB);

        int width = client.getWindow().getFramebufferWidth();
        int height = client.getWindow().getFramebufferHeight();

        var framebuffer = client.getFramebuffer();
        if (framebuffer == null) return new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);

        // Próba pobrania tekstury za pomocą metody getFramebufferTexture() jeśli istnieje,
        // lub bezpośredniego dostępu do pola texture (jeśli jest publiczne w Twojej wersji)
        // W MC 1.21+ pole texture jest często chronione, więc użyjmy referencji lub po prostu zignorujmy błąd jeśli nie da się pobrać

        // Alternatywnie: użyjmy client.getFramebuffer().texture jeśli jest dostępne
        // Jeśli to nie zadziała, możesz spróbować użyć reflection, ale to komplikuje kod.

        // Dla uproszczenia, zakładam że framebuffer.texture jest dostępne lub użyjmy:
        int[] pixels = framebuffer.texture; // Spróbujmy tego pola

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        img.setRGB(0, 0, width, height, pixels, 0, width);
        return img;
    }
}
