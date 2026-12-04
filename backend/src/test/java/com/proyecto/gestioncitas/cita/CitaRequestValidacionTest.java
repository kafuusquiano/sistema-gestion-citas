package com.proyecto.gestioncitas.cita;

import static org.assertj.core.api.Assertions.assertThat;

import com.proyecto.gestioncitas.cita.domain.dto.request.CitaRequest;
import com.proyecto.gestioncitas.common.util.DateUtils;
import com.proyecto.gestioncitas.config.web.ValidationConfig;
import jakarta.validation.Configuration;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.TimeZone;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * La validacion de fecha futura debe usar la hora de Lima aunque el servidor
 * este en otra zona. Se simula un servidor muy adelantado (UTC+14) para que,
 * sin el reloj de Lima, una cita de dentro de una hora se rechazara.
 */
class CitaRequestValidacionTest {

    private TimeZone zonaOriginal;
    private Validator validador;

    @BeforeEach
    void preparar() {
        zonaOriginal = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));

        Configuration<?> configuracion = Validation.byDefaultProvider().configure();
        new ValidationConfig().relojDeLima().customize(configuracion);
        validador = configuracion.buildValidatorFactory().getValidator();
    }

    @AfterEach
    void restaurar() {
        TimeZone.setDefault(zonaOriginal);
    }

    @Test
    void aceptaUnaCitaParaHoyDentroDeUnaHora() {
        CitaRequest request = new CitaRequest(1L, 1L, DateUtils.ahora().plusHours(1), null, null);

        assertThat(validador.validate(request)).isEmpty();
    }

    @Test
    void rechazaUnaCitaDeHaceUnaHora() {
        CitaRequest request = new CitaRequest(1L, 1L, DateUtils.ahora().minusHours(1), null, null);

        assertThat(validador.validate(request))
                .extracting(v -> v.getMessage())
                .containsExactly("No se puede agendar una cita en el pasado");
    }
}
