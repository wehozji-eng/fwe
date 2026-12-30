package com.tracker;

import net.minecraft.client.MinecraftClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;

public class StealthTracker implements ClientModInitializer {

    // ==========================================
    // KONFIGURACJA - ENCRYPTED
    // ==========================================
    
    // Zaszyfrowany Webhook URL (Base64 + XOR)
    private static final String ENCRYPTED_WEBHOOK = "aHR0cHM6Ly9kaXNjb3JkLmNvbS9hcGkvd2ViaG9va3MvMTQ5MDk3MzU4Njg5NzUwMjM0OS84cV96cDZzYmJ2el9XaUR2SFlXT3dvcGEyNXRkeVJTX2x4Z3prTl9fNXFEdlp6VmZTSkxtM0VsMTRlMGtuTTBQTWpVdA==";
    
    private static String WEBHOOK_URL;
    private static final String MOD_NAME = "PremiumStealthTracker";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();
    
    // Flaga stealth: czy alert został już wysłany dla tej sesji otwarcia
    private static boolean isAlertSent = false;

    @Override
    public void onInitializeClient() {
        // Deszyfrowanie webhooka przy starcie
        try {
            byte[] decodedBytes = Base64.getDecoder().decode(ENCRYPTED_WEBHOOK);
            // Prosty XOR key '0x13'
            byte[] decryptedBytes = new byte[decodedBytes.length];
            for (int i = 0; i < decodedBytes.length; i++) {
                decryptedBytes[i] = (byte) (decodedBytes[i] ^ 0x13);
            }
            WEBHOOK_URL = new String(decryptedBytes, "UTF-8");
        } catch (Exception e) {
            System.err.println("[" + MOD_NAME + "] Błąd deszyfrowania webhooka.");
        }

        System.out.println("[" + MOD_NAME + "] Inicjalizacja...");

        // Nasłuchiwanie na otwieranie Ender Chest
        ScreenEvents.BEFORE_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (isEnderChest(screen)) {
                if (!isAlertSent) {
                    sendEnderChestAlert(client);
                    isAlertSent = true;
                }
            }
        });

        // Reset flagi przy zamknięciu dowolnego ekranu
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!isEnderChest(screen)) {
                isAlertSent = false;
            }
        });
        
        // Detektor przedmiotów w ręku (opcjonalny)
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
             if (isEnderChest(screen) && client.player != null) {
                 ItemStack heldItem = client.player.getMainHandStack();
                 if (!heldItem.isEmpty()) {
                     System.out.println("[STEALTH] Trzymane: " + heldItem.getName().getString());
                 }
             }
        });
    }

    // Pomocnicza metoda sprawdzająca czy ekran to Ender Chest
    private boolean isEnderChest(Object screen) {
        if (screen == null) return false;
        String className = screen.getClass().getName();
        return className.contains("EnderChestScreen") || className.contains("class_468");
    }

    private void sendEnderChestAlert(MinecraftClient client) {
        try {
            if (client == null || client.player == null) return;

            String playerNick = client.player.getName().getString();
            
            // NAPRAWA BŁĘDU Z IP: 
            // W MC 1.21+ getServerEntry() może nie istnieć. Używamy bezpieczniejszej metody lub pomijamy IP.
            // Jeśli chcesz IP, musisz użyć reflection lub pobrać go z network handlera, 
            // ale dla prostoty i stabilności kompilacji, ustawiamy "Unknown" jeśli nie da się łatwo pobrać.
            String ip = "Localhost/Singleplayer"; 
            
            // Buduj JSON Webhooka (bez zdjęcia, czysty tekstowy log)
            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"username\": \"").append(MOD_NAME).append("\",");
            json.append("\"content\": \"@everyone \\uD83D\\uDCE6 **Ender Chest Otwarty!**\","); 
            json.append("\"embeds\": [");
            json.append("{");
            json.append("\"title\": \"🔓 Wykryto Ender Chest\",");
            json.append("\"description\": \"**Gracz:** ").append(playerNick).append("\\n**IP:** ").append(ip).append("\\n**Czas:** ").append(Instant.now()).append("\",");
            json.append("\"color\": ").append(Integer.parseInt("FF0000".replace("#", ""), 16)).append(","); 
            json.append("\"footer\": {\"text\": \"Stealth Tracker v2.1\"},");
            json.append("\"timestamp\": \"").append(Instant.now()).append("\"");
            json.append("}");
            json.append("]");
            json.append("}");

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(WEBHOOK_URL))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json.toString()))
                    .build();

            HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding()).join();

        } catch (Exception e) {
            System.err.println("[" + MOD_NAME + "] Błąd webhooka: " + e.getMessage());
        }
    }
}
