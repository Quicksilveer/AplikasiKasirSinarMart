package Layanan;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Server simulasi yang menyimpan data ke file JSON.
 * Dipakai unit test supaya test tidak mengubah database asli.
 *
 * @author Mikhael
 */
public class LayananServerFile extends LayananServer {
    private final Map<String, Map<String, Object>> dataTransaksi = new LinkedHashMap<>();
    private final File berkas;

    public LayananServerFile(File berkas) {
        this.berkas = berkas;
        baca();
    }

    @Override
    protected String simpanJikaBaru(String kunci, Map<String, Object> data) throws IOException {
        if (dataTransaksi.containsKey(kunci)) {
            return SUDAH_ADA;
        }
        dataTransaksi.put(kunci, data);
        simpan();
        return DITERIMA;
    }

    @Override
    public synchronized int getJumlahTransaksi() {
        return dataTransaksi.size();
    }

    @Override
    public synchronized boolean sudahAda(String kunci) {
        return dataTransaksi.containsKey(kunci);
    }

    @Override
    public synchronized List<Map<String, Object>> getSemuaTransaksi() {
        return new ArrayList<>(dataTransaksi.values());
    }

    @Override
    public String getKeterangan() {
        return "Server file " + berkas.getName();
    }

    @SuppressWarnings("unchecked")
    private void baca() {
        if (berkas == null || !berkas.exists()) {
            return;
        }
        try {
            List<Object> list = (List<Object>) Json.baca(Files.readString(berkas.toPath(), StandardCharsets.UTF_8));
            for (Object o : list) {
                Map<String, Object> m = (Map<String, Object>) o;
                dataTransaksi.put((String) m.get("kunci"), m);
            }
        } catch (IOException | RuntimeException e) {
            System.out.println("Data server tidak bisa dibaca: " + e.getMessage());
        }
    }

    private void simpan() throws IOException {
        if (berkas == null) {
            return;
        }
        berkas.getParentFile().mkdirs();
        PenyimpananLokal.tulisFile(berkas, Json.tulis(new ArrayList<Object>(dataTransaksi.values())));
    }
}
