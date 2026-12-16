
package com.mukanda.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.view.View;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

public class MainActivity extends Activity {

    private TextToSpeech voz;
    private SpeechRecognizer reconhecedor;
    private TextView estado;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(30, 40, 30, 30);

        TextView titulo = new TextView(this);
        titulo.setText("MUKANDA VOICE");
        titulo.setTextSize(28);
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
            if (reconhecedor != null) {
                reconhecedor.cancel();
            }
            estado.setText("Escuta cancelada.");
        });

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(
                new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        }
    }

    private void iniciarEscuta() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            responder("O reconhecimento de voz não está disponível.");
            return;
        }

        if (reconhecedor != null) {
            reconhecedor.destroy();
        }

        reconhecedor = SpeechRecognizer.createSpeechRecognizer(this);

        reconhecedor.setRecognitionListener(new RecognitionListener() {
            @Override
            public void onReadyForSpeech(Bundle params) {
                estado.setText("Estou a ouvir...");
            }

            @Override public void onBeginningOfSpeech() {}
            @Override public void onRmsChanged(float rmsdB) {}
            @Override public void onBufferReceived(byte[] buffer) {}

            @Override
            public void onEndOfSpeech() {
                estado.setText("A processar...");
            }

            @Override
            public void onError(int error) {
                estado.setText("Não consegui perceber. Tenta novamente.");
            }

            @Override
            public void onResults(Bundle results) {
                ArrayList<String> textos =
                    results.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION);

                if (textos != null && !textos.isEmpty()) {
                    executarComando(textos.get(0));
                }
            }

            @Override public void onPartialResults(Bundle results) {}
            @Override public void onEvent(int eventType, Bundle params) {}
        });

        Intent pedido = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        pedido.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        pedido.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-PT");
        pedido.putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-PT");
        pedido.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);

        reconhecedor.startListening(pedido);
    }

    private void executarComando(String frase) {
        String comando = frase.toLowerCase(Locale.ROOT).trim();

        estado.setText("Ouvi: " + frase);

        if (comando.contains("olá") ||
            comando.contains("ola") ||
            comando.contains("bom dia") ||
            comando.contains("boa tarde") ||
            comando.contains("boa noite")) {
            responder("Olá! Sou o Mukanda Voice. Como posso ajudar?");
        }
        else if (comando.contains("quem és") ||
                 comando.contains("quem es")) {
            responder("Sou o Mukanda Voice, o teu assistente virtual.");
        }
        else if (comando.contains("definições") ||
                 comando.contains("configurações")) {
            responder("Vou abrir as definições.");
            startActivity(new Intent(
                android.provider.Settings.ACTION_SETTINGS));
        }
        else if (comando.contains("ligar para") ||
                 comando.contains("telefonar para") ||
                 comando.contains("chamar")) {
            String numero = comando.replaceAll("[^0-9]", "");

            if (numero.length() >= 6) {
                responder("Vou abrir o marcador para confirmares a chamada.");
                Intent chamada = new Intent(Intent.ACTION_DIAL);
                chamada.setData(Uri.parse("tel:" + numero));
                startActivity(chamada);
            } else {
                responder("Não consegui identificar o número. Repete, por favor.");
            }
        }
        else if (comando.contains("ajuda")) {
            responder("Podes dizer olá, perguntar quem sou, abrir as definições ou pedir para ligar para um número.");
        }
        else {
            responder("Ainda não sei executar esse comando. Diz ajuda para conhecer os comandos disponíveis.");
        }
    }

    private void responder(String mensagem) {
        estado.setText(mensagem);
        if (voz != null) {
            voz.speak(mensagem, TextToSpeech.QUEUE_FLUSH, null, "mukanda");
        }
    }

    @Override
    protected void onDestroy() {
        if (reconhecedor != null) {
            reconhecedor.destroy();
        }
        if (voz != null) {
            voz.stop();
            voz.shutdown();
        }
        super.onDestroy();
    }
}
