package com.proyecto.gestioncitas.notificacion.service.impl;

import com.proyecto.gestioncitas.notificacion.exception.NotificacionException;
import com.proyecto.gestioncitas.notificacion.service.EmailService;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Envia correo por la API HTTP de Brevo en lugar de SMTP.
 *
 * Existe porque el plan gratuito de Render no logra abrir conexiones SMTP
 * salientes: todos los envios a smtp.gmail.com:587 terminaban en timeout. La
 * API de Brevo va por HTTPS (puerto 443), que si esta permitido.
 *
 * Se activa con app.correo.proveedor=brevo; sin esa propiedad sigue usandose
 * EmailServiceImpl con SMTP, que es lo que usa el entorno local con Mailtrap.
 */
@Service
@ConditionalOnProperty(name = "app.correo.proveedor", havingValue = "brevo")
public class BrevoEmailService implements EmailService {

    private static final Logger log = LoggerFactory.getLogger(BrevoEmailService.class);

    private static final String URL_BREVO = "https://api.brevo.com/v3/smtp/email";
    private static final Duration TIEMPO_CONEXION = Duration.ofSeconds(10);
    private static final Duration TIEMPO_LECTURA = Duration.ofSeconds(20);

    private final RestClient cliente;
    private final String apiKey;
    private final String remitente;
    private final String nombreRemitente;
    private final boolean habilitado;

    public BrevoEmailService(
            @Value("${app.correo.brevo.api-key:}") String apiKey,
            @Value("${app.correo.remitente:no-responder@acapulco.gob.pe}") String remitente,
            @Value("${app.correo.nombre-remitente:Centro de Salud Acapulco}") String nombreRemitente,
            @Value("${app.correo.habilitado:true}") boolean habilitado) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.remitente = remitente;
        this.nombreRemitente = nombreRemitente;
        this.habilitado = habilitado;

        // Sin tiempos maximos, un servicio que no responde dejaria colgado el
        // hilo del planificador de reintentos.
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(TIEMPO_CONEXION);
        fabrica.setReadTimeout(TIEMPO_LECTURA);
        this.cliente = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public void enviar(String destinatario, String asunto, String cuerpo) {
        if (!estaConfigurado()) {
            throw new NotificacionException("No hay clave de API de Brevo configurada");
        }

        Map<String, Object> peticion = Map.of(
                "sender", Map.of("email", remitente, "name", nombreRemitente),
                "to", List.of(Map.of("email", destinatario)),
                "subject", asunto,
                "htmlContent", cuerpo);

        try {
            cliente.post()
                    .uri(URL_BREVO)
                    .header("api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(peticion)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            // La respuesta de Brevo explica el motivo (remitente sin verificar,
            // clave invalida, limite diario). Nunca incluye la clave.
            throw new NotificacionException("Brevo rechazo el correo a %s: %d %s"
                    .formatted(destinatario, e.getStatusCode().value(), e.getResponseBodyAsString()), e);
        } catch (RestClientException e) {
            throw new NotificacionException(
                    "No se pudo contactar a Brevo para enviar el correo a %s: %s"
                            .formatted(destinatario, e.getMessage()), e);
        }
    }

    @Override
    public boolean estaConfigurado() {
        boolean listo = habilitado && !apiKey.isEmpty();
        if (!listo) {
            log.debug("Brevo sin clave de API: los avisos quedaran solo en la aplicacion");
        }
        return listo;
    }
}
