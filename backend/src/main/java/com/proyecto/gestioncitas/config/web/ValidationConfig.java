package com.proyecto.gestioncitas.config.web;

import com.proyecto.gestioncitas.common.util.DateUtils;
import java.time.Clock;
import org.springframework.boot.validation.autoconfigure.ValidationConfigurationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Reloj de Bean Validation en la zona del establecimiento.
 *
 * Las anotaciones @Future y @Past comparan un LocalDateTime contra el reloj
 * que entrega el validador, que por defecto usa la zona del servidor. Render
 * corre en UTC, cinco horas por delante de Lima, de modo que una cita para hoy
 * a las 12:00 se rechazaba como "pasada" si en UTC ya eran mas de las 12:00.
 * Con este reloj, la validacion compara contra la hora de Lima.
 */
@Configuration
public class ValidationConfig {

    @Bean
    public ValidationConfigurationCustomizer relojDeLima() {
        return configuracion -> configuracion.clockProvider(() -> Clock.system(DateUtils.ZONA));
    }
}
