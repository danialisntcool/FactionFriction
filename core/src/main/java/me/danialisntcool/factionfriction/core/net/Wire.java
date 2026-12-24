package me.danialisntcool.factionfriction.core.net;

import me.danialisntcool.factionfriction.core.model.ChunkRef;
import me.danialisntcool.factionfriction.core.model.Site;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class Wire {
    public static final class Out {
        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream(256);

        public Out var(int value) {
            int rest = value;
            while ((rest & ~0x7F) != 0) {
                bytes.write(rest & 0x7F | 0x80);
                rest >>>= 7;
            }
            bytes.write(rest);
            return this;
        }

        public Out int32(int value) {
            bytes.writeBytes(ByteBuffer.allocate(4).putInt(value).array());
            return this;
        }

        public Out int64(long value) {
            bytes.writeBytes(ByteBuffer.allocate(8).putLong(value).array());
            return this;
        }

        public Out flag(boolean value) {
            bytes.write(value ? 1 : 0);
            return this;
        }

        public Out text(String value) {
            return blob(value.getBytes(StandardCharsets.UTF_8));
        }

        public Out blob(byte[] value) {
            var(value.length);
            bytes.writeBytes(value);
            return this;
        }

        public Out id(UUID value) {
            return int64(value.getMostSignificantBits()).int64(value.getLeastSignificantBits());
        }

        public Out optionalId(UUID value) {
            flag(value != null);
            return value == null ? this : id(value);
        }

        public Out site(Site site) {
            return text(site.world()).int32(site.x()).int32(site.y()).int32(site.z());
        }

        public Out chunk(ChunkRef chunk) {
            return text(chunk.world()).int32(chunk.x()).int32(chunk.z());
        }

        public Out choice(Enum<?> value) {
            return var(value.ordinal());
        }

        public <T> Out list(List<T> values, BiConsumer<Out, T> writer) {
            var(values.size());
            values.forEach(value -> writer.accept(this, value));
            return this;
        }

        public byte[] done() {
            return bytes.toByteArray();
        }
    }

    public static final class In {
        private final ByteBuffer bytes;

        public In(byte[] source) {
            bytes = ByteBuffer.wrap(source);
        }

        public int var() {
            int value = 0;
            for (int shift = 0; shift < 35; shift += 7) {
                byte next = bytes.get();
                value |= (next & 0x7F) << shift;
                if (next >= 0) {
                    return value;
                }
            }
            throw new IllegalArgumentException("Number is too long");
        }

        public int int32() {
            return bytes.getInt();
        }

        public long int64() {
            return bytes.getLong();
        }

        public boolean flag() {
            return bytes.get() != 0;
        }

        public String text(int limit) {
            String value = new String(blob(limit * 4), StandardCharsets.UTF_8);
            if (value.length() > limit) {
                throw new IllegalArgumentException("Text is too long");
            }
            return value;
        }

        public byte[] blob(int limit) {
            int length = var();
            if (length < 0 || length > limit || length > bytes.remaining()) {
                throw new IllegalArgumentException("Data is too long");
            }
            byte[] value = new byte[length];
            bytes.get(value);
            return value;
        }

        public UUID id() {
            return new UUID(int64(), int64());
        }

        public UUID optionalId() {
            return flag() ? id() : null;
        }

        public Site site() {
            return new Site(text(128), int32(), int32(), int32());
        }

        public ChunkRef chunk() {
            return new ChunkRef(text(128), int32(), int32());
        }

        public <E extends Enum<E>> E choice(Class<E> type) {
            E[] values = type.getEnumConstants();
            int index = var();
            if (index < 0 || index >= values.length) {
                throw new IllegalArgumentException("Unknown " + type.getSimpleName());
            }
            return values[index];
        }

        public <T> List<T> list(int limit, Function<In, T> reader) {
            int size = var();
            if (size < 0 || size > limit) {
                throw new IllegalArgumentException("List is too long");
            }
            var values = new ArrayList<T>(Math.min(size, 256));
            for (int i = 0; i < size; i++) {
                values.add(reader.apply(this));
            }
            return List.copyOf(values);
        }

        public boolean finished() {
            return !bytes.hasRemaining();
        }
    }

    private Wire() {}
}
