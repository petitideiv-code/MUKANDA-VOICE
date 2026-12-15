package com.mukanda.voice;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.widget.*;
import java.util.*;
import java.security.MessageDigest;

public class MainActivity extends Activity {
    private TextView status, heard, profileStatus;
    private Spinner language, voice;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String lang = "pt-PT";
    private static final String PREFS = "mukanda_local";
    private static final String KEY_PROFILE = "voice_profile_created";
    private static final String KEY_HASH = "voice_phrase_hash";
    private final String[] enrollmentPhrases = {
        "Eu sou o proprietário do MUKANDA",
        "MUKANDA reconhece a minha voz",
        "Autorizo este telefone a receber os meus comandos"
    };
    private int enrollmentIndex = 0;
    private final ArrayList<String> samples = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        buildUI();
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                ttsReady = true;
                configureVoice();
            }
        });
        if (SpeechRecognizer.isRecognitionAvailable(this)) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                public void onReadyForSpeech(Bundle p) { status.setText("A ouvir…"); }
                public void onBeginningOfSpeech() { status.setText("A reconhecer…"); }
                public void onRmsChanged(float r) {}
                public void onBufferReceived(byte[] b) {}
                public void onEndOfSpeech() { status.setText("A processar…"); }
                public void onError(int e) { status.setText("Não reconheci. Tenta novamente."); }
                public void onResults(Bundle b) {
                    ArrayList<String> r = b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (r != null && !r.isEmpty()) onRecognized(r.get(0));
                    status.setText("Pronto");
                }
                public void onPartialResults(Bundle b) {}
                public void onEvent(int t, Bundle p) {}
            });
        }
        refreshProfile();
    }

    private void buildUI() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(26, 30, 26, 24);
        root.setBackgroundColor(0xFFF3F7FA);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("MUKANDA VOICE");
        title.setTextSize(28);
        title.setTextColor(0xFF102A43);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("O teu assistente de voz • versão 0.2");
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setTextColor(0xFF52606D);
        root.addView(subtitle);

        status = label(root, "Pronto para começar", 18, 0xFF087E8B);
        heard = label(root, "Comando reconhecido: nenhum", 15, 0xFF334E68);
        profileStatus = label(root, "", 14, 0xFF334E68);

        label(root, "IDIOMA DE RECONHECIMENTO", 13, 0xFF52606D);
        language = new Spinner(this);
        language.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Português", "English", "Kimbundu — experimental"}));
        language.setOnItemSelectedListener(new SimpleSelectListener(pos -> {
            lang = pos == 1 ? "en-US" : "pt-PT";
            if (pos == 2) speak("O suporte de reconhecimento em Kimbundu ainda está em desenvolvimento.");
        }));
        root.addView(language);

        label(root, "VOZ DE RESPOSTA", 13, 0xFF52606D);
        voice = new Spinner(this);
        voice.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Voz padrão", "Preferir feminina", "Preferir masculina"}));
        voice.setOnItemSelectedListener(new SimpleSelectListener(pos -> configureVoice()));
        root.addView(voice);

        Button enroll = button(root, "🔐 CADASTRAR / REGRAVAR VOZ PRINCIPAL");
        enroll.setOnClickListener(v -> beginEnrollment());

        Button listen = button(root, "🎙 FALAR COM MUKANDA");
        listen.setOnClickListener(v -> startRecognition(false));

        Button settings = button(root, "⚙ ABRIR DEFINIÇÕES DO TELEFONE");
        settings.setOnClickListener(v -> startActivity(new Intent(Settings.ACTION_SETTINGS)));

        TextView safety = label(root,
            "Privacidade: o cadastro desta versão guarda apenas uma referência local das frases reconhecidas. Isto NÃO é biometria vocal e não prova a identidade do locutor. Não uses esta versão para autorizar pagamentos, apagar dados ou outras ações sensíveis.",
            12, 0xFF52606D);
        safety.setPadding(0, 20, 0, 0);
        setContentView(scroll);
    }

    private TextView label(LinearLayout parent, String text, int size, int color) {
        TextView v = new TextView(this);
        v.setText(text); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0, 13, 0, 7); parent.addView(v); return v;
    }

    private Button button(LinearLayout parent, String text) {
        Button b = new Button(this); b.setText(text); parent.addView(b); return b;
    }

    private interface Selected { void run(int pos); }
    private class SimpleSelectListener implements android.widget.AdapterView.OnItemSelectedListener {
        Selected selected; SimpleSelectListener(Selected s) { selected = s; }
        public void onNothingSelected(android.widget.AdapterView<?> p) {}
        public void onItemSelected(android.widget.AdapterView<?> p, android.view.View v, int pos, long id) { selected.run(pos); }
    }

    private void beginEnrollment() {
        if (!hasMic()) return;
        samples.clear(); enrollmentIndex = 0;
        status.setText("Cadastro iniciado");
        speak("Vamos cadastrar três frases. Repete cada frase depois do sinal.");
        promptEnrollment();
    }

    private void promptEnrollment() {
        if (enrollmentIndex >= enrollmentPhrases.length) {
            String joined = String.join("|", samples);
            String hash = sha256(joined);
            getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putBoolean(KEY_PROFILE, true).putString(KEY_HASH, hash).apply();
            refreshProfile();
            status.setText("Cadastro concluído");
            speak("Cadastro de frases concluído. Atenção: isto ainda não é autenticação biométrica da voz.");
            return;
        }
        String phrase = enrollmentPhrases[enrollmentIndex];
        heard.setText("Frase " + (enrollmentIndex + 1) + " de 3: " + phrase);
        speak("Repete esta frase: " + phrase);
        status.postDelayed(() -> startRecognition(true), 1800);
    }

    private void onRecognized(String result) {
        heard.setText("Ouvi: " + result);
        if (enrollmentIndex < enrollmentPhrases.length && enrollmentMode) {
            samples.add(result.trim().toLowerCase(Locale.ROOT));
            enrollmentIndex++;
            promptEnrollment();
            return;
        }
        handleCommand(result);
    }

    private boolean enrollmentMode = false;

    private void startRecognition(boolean enrolling) {
        enrollmentMode = enrolling;
        if (!hasMic()) return;
        if (recognizer == null) {
            status.setText("Serviço de reconhecimento indisponível.");
            return;
        }
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang);
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        try { recognizer.startListening(i); }
        catch (Exception ex) { status.setText("Não foi possível iniciar o microfone."); }
    }

    private boolean hasMic() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 7); return false;
        }
        return true;
    }

    private void handleCommand(String raw) {
        String c = raw.toLowerCase(Locale.ROOT);
        if (c.contains("abrir defini") || c.contains("open settings") || c.equals("definições")) {
            speak("A abrir as definições.");
            startActivity(new Intent(Settings.ACTION_SETTINGS));
        } else if (c.contains("wifi") || c.contains("wi-fi")) {
            speak("A abrir as definições de Wi-Fi.");
            startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS));
        } else if (c.contains("bluetooth")) {
            speak("A abrir as definições de Bluetooth.");
            startActivity(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
        } else if (c.contains("volume")) {
            speak("Podes ajustar o volume com os botões laterais nesta versão.");
        } else if (c.contains("quem és") || c.contains("who are you")) {
            speak("Sou o MUKANDA, o teu assistente de voz em desenvolvimento.");
        } else {
            speak("Comando recebido. Esta ação ainda não foi adicionada.");
        }
    }

    private void configureVoice() {
        if (!ttsReady || voice == null) return;
        int pos = voice.getSelectedItemPosition();
        tts.setPitch(pos == 1 ? 1.12f : pos == 2 ? 0.88f : 1.0f);
    }

    private void speak(String text) {
        if (ttsReady) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mukanda");
    }

    private void refreshProfile() {
        boolean exists = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_PROFILE, false);
        profileStatus.setText(exists ? "Perfil de frases criado neste telefone (não é verificação biométrica)." :
            "Voz principal: ainda não cadastrada.");
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes("UTF-8"));
            StringBuilder out = new StringBuilder();
            for (byte b : digest) out.append(String.format("%02x", b));
            return out.toString();
        } catch (Exception e) { return ""; }
    }

    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == 7 && r.length > 0 && r[0] == PackageManager.PERMISSION_GRANTED) {
            status.setText("Microfone autorizado. Toca novamente para falar.");
        }
    }

    @Override protected void onDestroy() {
        if (recognizer != null) recognizer.destroy();
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }
}
