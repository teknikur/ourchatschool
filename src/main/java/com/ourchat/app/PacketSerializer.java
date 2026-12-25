/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.ourchat.app;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;

/**
 *
 * @author artur.berggard
 */
public final class PacketSerializer {

    private static final Gson GSON = new GsonBuilder().registerTypeAdapter(LocalDateTime.class, new LocalDateTimeAdapter()).disableHtmlEscaping().create();

    private PacketSerializer() {

    }

    public static String serialize(Packet packet) {
        Objects.requireNonNull(packet, "Packet cannot be null");
        return GSON.toJson(packet);
    }

    public static Packet deserialize(String json) {
        if (json == null || json.isBlank()) {
            throw new JsonParseException("Cannot deserialize null or empty JSON payload");

        }

        Packet packet = GSON.fromJson(json, Packet.class);

        if (packet == null || packet.getType() == null) {
            throw new JsonParseException("Malformed packet: missing 'type' field");
        }
        return packet;
    }

    private static final class LocalDateTimeAdapter extends TypeAdapter<LocalDateTime> {

        @Override
        public void write(JsonWriter out, LocalDateTime value) throws IOException {
            if (value == null) {
                out.nullValue();
            } else {
                out.value(value.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));
            }
        }

        @Override
        public LocalDateTime read(JsonReader in) throws IOException {
            if (in.peek() == JsonToken.NULL) {
                in.nextNull();
                return null;
            }
            return LocalDateTime.parse(in.nextString(), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        }
    }
}
