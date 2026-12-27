
package com.mukanda.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.ContactsContract;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class MainActivity extends Activity {

    private TextToSpeech voz;
    private SpeechRecognizer reconhecedor;
    private Handler gestorEscuta = new Handler(Looper.getMainLooper());
private boolean escutaAtiva = false;
    private static final long TEMPO_ESCUTA = 120000;
private long inicioEscuta = 0;
    private TextView estado;
    private SharedPreferences memoria;

    private static final int PERMISSAO_AUDIO = 1;
    private static final int PERMISSAO_CONTACTOS = 2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        memoria = getSharedPreferences("MukandaMemoria",
                MODE_PRIVATE);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 40, 30, 30);

        TextView titulo = new TextView(this);
        titulo.setText("MUKANDA VOICE 0.7");
        titulo.setTextSize(27);
        layout.addView(titulo);

        estado = new TextView(this);
        estado.setText("Olá! Sou o Mukanda. Estou pronto.");
        estado.setTextSize(18);
        layout.addView(estado);

        Button falar = new Button(this);
        falar.setText("Falar com Mukanda");
        layout.addView(falar);

        Button cancelar = new Button(this);
        cancelar.setText("Cancelar");
        layout.addView(cancelar);

        setContentView(layout);

        voz = new TextToSpeech(this, resultado -> {
            if (resultado == TextToSpeech.SUCCESS) {
                voz.setLanguage(new Locale("pt", "PT"));
            }
        });

        falar.setOnClickListener(v -> iniciarEscuta());
        
        cancelar.setOnClickListener(v -> {

    escutaAtiva = false;

    gestorEscuta.removeCallbacksAndMessages(null);

    if (reconhecedor != null) {
        reconhecedor.cancel();
        reconhecedor.destroy();
        reconhecedor = null;
    }

    estado.setText("Escuta cancelada.");
    responder("Estou em pausa. Chama-me quando precisares.");
});

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
        == PackageManager.PERMISSION_GRANTED) {

    iniciarEscuta();

} else {
    requestPermissions(
        new String[]{Manifest.permission.RECORD_AUDIO},
        PERMISSAO_AUDIO);
}}
    private String normalizar(String texto) {
        String resultado = Normalizer.normalize(
            texto.toLowerCase(Locale.ROOT),
            Normalizer.Form.NFD);

        return resultado.replaceAll("\\p{M}", "").trim();
    }

    private void iniciarEscuta() {

    escutaAtiva = true;

    if (!SpeechRecognizer.isRecognitionAvailable(this)) {
        responder("O reconhecimento de voz não está disponível.");
        return;
    }

    gestorEscuta.removeCallbacksAndMessages(null);

    if (reconhecedor != null) {
        reconhecedor.destroy();
    }

    reconhecedor = SpeechRecognizer.createSpeechRecognizer(this);

    reconhecedor.setRecognitionListener(new RecognitionListener() {

        @Override
        public void onReadyForSpeech(Bundle params) {
            estado.setText("Mukanda está à escuta...");
        }

        @Override public void onBeginningOfSpeech() {}
        @Override public void onRmsChanged(float rmsdB) {}
        @Override public void onBufferReceived(byte[] buffer) {}

        @Override
        public void onEndOfSpeech() {
            estado.setText("A processar a tua fala...");
        }

        @Override
        public void onError(int error) {
            if (escutaAtiva) {
                estado.setText("A preparar nova escuta...");

                gestorEscuta.postDelayed(() -> {
                    if (escutaAtiva && !isFinishing()) {
                        iniciarEscuta();
                    }
                }, 1000);
            }
        }

        @Override
        public void onResults(Bundle results) {

            ArrayList<String> textos =
                results.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION);

            if (textos != null && !textos.isEmpty()) {
                executarComando(textos.get(0));
            }

            if (escutaAtiva) {
                gestorEscuta.postDelayed(() -> {
                    if (escutaAtiva && !isFinishing()) {
                        iniciarEscuta();
                    }
                }, 2500);
            }
        }

        @Override public void onPartialResults(Bundle results) {}
        @Override public void onEvent(int eventType, Bundle params) {}
    });

    Intent pedido = new Intent(
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH);

    pedido.putExtra(
        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);

    pedido.putExtra(
        RecognizerIntent.EXTRA_LANGUAGE, "pt-PT");

    pedido.putExtra(
        RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
        3000);

    pedido.putExtra(
        RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
        3000);

    reconhecedor.startListening(pedido);

    gestorEscuta.postDelayed(() -> {
        if (escutaAtiva && !isFinishing()) {
            iniciarEscuta();
        }
    }, TEMPO_ESCUTA);
}

    private void executarComando(String frase) {
        String comando = normalizar(frase);
        estado.setText("Ouvi: " + frase);

        // ENSINAR UM NOME NOVO
        if (comando.startsWith("aprende que ") ||
            comando.startsWith("guarda que ")) {

            String dados = comando.startsWith("aprende que ")
                ? comando.substring("aprende que ".length())
                : comando.substring("guarda que ".length());

            String[] partes = dados.split(" significa ", 2);

            if (partes.length == 2 &&
                !partes[0].trim().isEmpty() &&
                !partes[1].trim().isEmpty()) {

                String apelido = partes[0].trim();
                String aplicacao = partes[1].trim();

                memoria.edit()
                    .putString(apelido, aplicacao)
                    .apply();

                responder("Aprendi! Quando disseres " +
                    apelido + ", vou procurar " + aplicacao + ".");
            } else {
                responder("Diz: aprende que jogo azul significa Free Fire.");
            }
            return;
        }

        // APAGAR UM NOME APRENDIDO
        if (comando.startsWith("esquece ") ||
            comando.startsWith("apaga o nome ") ||
            comando.startsWith("apaga nome ")) {

            String apelido = comando
                .replaceFirst("^(esquece|apaga o nome|apaga nome)\\s+", "")
                .trim();

            if (memoria.contains(apelido)) {
                memoria.edit().remove(apelido).apply();
                responder("Apaguei o nome " + apelido + " da minha memória.");
            } else {
                responder("Não encontrei esse nome na minha memória.");
            }
            return;
        }

        // CONSULTAR A MEMÓRIA
        if (comando.contains("que nomes aprendeste") ||
            comando.contains("quais sao os nomes") ||
            comando.contains("mostra a memoria") ||
            comando.contains("lista os nomes")) {

            mostrarMemoria();
            return;
        }

        // SAUDAÇÕES
        if (comando.equals("ola") ||
            comando.contains("ola mukanda") ||
            comando.contains("bom dia") ||
            comando.contains("boa tarde") ||
            comando.contains("boa noite")) {

            responder("Olá! Sou o Mukanda Voice. Como posso ajudar?");
            return;
        }

        if (comando.contains("quem es")) {
            responder("Sou o Mukanda Voice, o teu assistente virtual.");
            return;
        }

        // CHAMADAS
        if (comando.contains("ligar para") ||
            comando.contains("telefonar para") ||
            comando.contains("chamar")) {

            String destino = comando
                .replace("ligar para", "")
                .replace("telefonar para", "")
                .replace("chamar", "")
                .trim();

            String numero = destino.replaceAll("[^0-9]", "");

            if (numero.length() >= 6) {
                abrirMarcador(numero);
            } else if (!destino.isEmpty()) {
                procurarContacto(destino);
            } else {
                responder("Diz o nome ou o número do contacto.");
            }
            return;
        }

        // DEFINIÇÕES
        if (comando.contains("definicoes") ||
            comando.contains("configuracoes")) {

            responder("Vou abrir as definições.");
            startActivity(new Intent(
                android.provider.Settings.ACTION_SETTINGS));
            return;
        }

        // ABRIR APLICAÇÕES E JOGOS
        if (comando.startsWith("abre ") ||
            comando.startsWith("abrir ") ||
            comando.startsWith("inicia ") ||
            comando.startsWith("executa ") ||
            comando.startsWith("joga ")) {

            String nome = comando.replaceFirst(
                "^(abre|abrir|inicia|executa|joga)\\s+", "").trim();

            abrirAplicacao(nome);
            return;
        }

        if (comando.contains("ajuda")) {
            responder("Podes pedir para ligar para um contacto, abrir jogos e aplicações ou ensinar novos nomes.");
            return;
        }

        responder("Ainda não conheço esse comando.");
    }

    private void mostrarMemoria() {
        Map<String, ?> dados = new TreeMap<>(memoria.getAll());

        if (dados.isEmpty()) {
            responder("Ainda não aprendi nenhum nome personalizado.");
            return;
        }

        StringBuilder lista = new StringBuilder(
            "Os nomes que aprendi são: ");

        for (Map.Entry<String, ?> entrada : dados.entrySet()) {
            lista.append(entrada.getKey())
                .append(" significa ")
                .append(entrada.getValue())
                .append(". ");
        }

        responder(lista.toString());
    }
    
private void abrirAplicacao(String nome) {
    String destino = memoria.getString(nome, nome);

    destino = normalizar(destino)
            .replace("tik tok", "tiktok")
            .replace("tic toc", "tiktok");

    PackageManager gestor = getPackageManager();

    List<ApplicationInfo> aplicacoes =
            gestor.getInstalledApplications(0);

    for (ApplicationInfo app : aplicacoes) {
        String nomeApp = normalizar(
                app.loadLabel(gestor).toString())
                .replace("tik tok", "tiktok")
                .replace("tic toc", "tiktok");

        if (nomeApp.contains(destino) ||
                destino.contains(nomeApp)) {

            Intent abrir =
                    gestor.getLaunchIntentForPackage(app.packageName);

            if (abrir != null &&
                    !app.packageName.equals(getPackageName())) {

                responder("Vou abrir " +
                        app.loadLabel(gestor).toString());

                startActivity(abrir);
                return;
            }
        }
    }

    responder("Não encontrei essa aplicação. Verifica se está instalada.");
}
    
    private void procurarContacto(String nome) {
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                new String[]{Manifest.permission.READ_CONTACTS},
                PERMISSAO_CONTACTOS);

            responder("Preciso de autorização para consultar os contactos. Depois repete o pedido.");
            return;
        }

        Cursor cursor = null;

        try {
            cursor = getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                new String[]{
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                },
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                    + " LIKE ?",
                new String[]{"%" + nome + "%"},
                null
            );

            if (cursor != null && cursor.moveToFirst()) {
                String nomeEncontrado = cursor.getString(0);
                String numero = cursor.getString(1);

                responder("Encontrei " + nomeEncontrado +
                    ". Vou abrir o marcador para confirmares.");

                abrirMarcador(numero);
            } else {
                responder("Não encontrei esse contacto. Podes ditar o número.");
            }

        } catch (Exception e) {
            responder("Não consegui consultar os contactos.");
        } finally {
            if (cursor != null) cursor.close();
        }
    }

    private void abrirMarcador(String numero) {
        responder("Vou abrir o marcador para confirmares a chamada.");

        Intent chamada = new Intent(Intent.ACTION_DIAL);
        chamada.setData(Uri.parse(
            "tel:" + numero.replaceAll("[^0-9+]", "")));

        startActivity(chamada);
    }

    private void responder(String mensagem) {
        estado.setText(mensagem);

        if (voz != null) {
            voz.speak(mensagem, TextToSpeech.QUEUE_FLUSH,
                null, "mukanda");
        }
    }

    @Override
public void onRequestPermissionsResult(
        int requestCode, String[] permissions, int[] grantResults) {

    super.onRequestPermissionsResult(
        requestCode, permissions, grantResults);

    if (grantResults.length == 0) {
        return;
    }

    if (requestCode == PERMISSAO_AUDIO) {

        if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            responder("Microfone autorizado. Estou pronto para ouvir.");
            iniciarEscuta();
        } else {
            responder("Preciso de autorização para utilizar o microfone.");
        }

    } else if (requestCode == PERMISSAO_CONTACTOS) {

        if (grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            responder("Autorização concedida. Podes repetir o pedido.");
        } else {
            responder("Preciso de autorização para consultar os contactos.");
        }
    }
}

    @Override
protected void onDestroy() {
    escutaAtiva = false;
    gestorEscuta.removeCallbacksAndMessages(null);

    if (reconhecedor != null) {
        reconhecedor.destroy();
        reconhecedor = null;
    }

    if (voz != null) {
        voz.stop();
        voz.shutdown();
    }

    super.onDestroy();
}
