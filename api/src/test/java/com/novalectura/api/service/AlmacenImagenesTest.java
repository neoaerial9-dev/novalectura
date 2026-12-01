package com.novalectura.api.service;

import com.novalectura.api.exception.RecursoNoEncontradoException;
import com.novalectura.api.exception.SolicitudInvalidaException;
import com.novalectura.api.model.Imagen;
import com.novalectura.api.repository.ImagenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AlmacenImagenesTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0};
    private static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0};
    private static final byte[] WEBP = {'R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P', 0};
    private static final String UUID_A = "00000000-0000-0000-0000-00000000000a";
    private static final String UUID_B = "00000000-0000-0000-0000-00000000000b";

    @Mock ImagenRepository imagenRepository;
    @InjectMocks AlmacenImagenes almacen;

    private MockMultipartFile archivo(byte[] contenido, String nombre, String tipo) {
        return new MockMultipartFile("archivo", nombre, tipo, contenido);
    }

    @Test
    void guardar_png_devuelveRuta() {
        String ruta = almacen.guardar(archivo(PNG, "portada.png", "image/png"));

        ArgumentCaptor<Imagen> captor = ArgumentCaptor.forClass(Imagen.class);
        verify(imagenRepository).save(captor.capture());
        Imagen guardada = captor.getValue();
        assertThat(ruta).matches("/api/imagenes/[0-9a-f-]{36}\\.png");
        assertThat(ruta).isEqualTo(AlmacenImagenes.PREFIJO + guardada.getNombre());
        assertThat(guardada.getContenido()).isEqualTo(PNG);
        assertThat(guardada.getTipo()).isEqualTo("image/png");
        assertThat(guardada.getFechaSubida()).isNotNull();
    }

    @Test
    void guardar_detectaContenido() {
        assertThat(almacen.guardar(archivo(JPG, "a.bin", "application/octet-stream"))).endsWith(".jpg");
        assertThat(almacen.guardar(archivo(WEBP, "b.bin", "application/octet-stream"))).endsWith(".webp");
    }

    @Test
    void guardar_archivoQueNoEsImagen() {
        MockMultipartFile falso = archivo("<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8), "x.png", "image/png");

        assertThatThrownBy(() -> almacen.guardar(falso)).isInstanceOf(SolicitudInvalidaException.class);

        verifyNoInteractions(imagenRepository);
    }

    @Test
    void cargar_devuelveContenido() {
        String nombre = UUID_A + ".png";
        when(imagenRepository.findById(nombre))
                .thenReturn(Optional.of(Imagen.builder().nombre(nombre).tipo("image/png").contenido(PNG).build()));

        AlmacenImagenes.ImagenLeida leida = almacen.cargar(nombre);

        assertThat(leida.contenido()).isEqualTo(PNG);
        assertThat(leida.tipo()).isEqualTo("image/png");
    }

    @Test
    void cargar_imagenInexistente() {
        when(imagenRepository.findById(UUID_A + ".png")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> almacen.cargar(UUID_A + ".png")).isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void eliminar_imagenPropia() {
        almacen.eliminar(AlmacenImagenes.PREFIJO + UUID_A + ".png");

        verify(imagenRepository).deleteById(UUID_A + ".png");
    }

    @Test
    void eliminar_ignoraUrls() {
        almacen.eliminar(null);
        almacen.eliminar("https://sitio.com/foto.png");
        almacen.eliminar("/api/imagenes/../../x");

        verifyNoInteractions(imagenRepository);
    }

    @Test
    void limpiarHuerfanas_borraAntiguas() {
        when(imagenRepository.findNombresSubidosAntesDe(any(Instant.class)))
                .thenReturn(List.of(UUID_A + ".png", UUID_B + ".png"));

        int borradas = almacen.limpiarHuerfanas(Set.of(AlmacenImagenes.PREFIJO + UUID_A + ".png"), Duration.ofHours(24));

        assertThat(borradas).isEqualTo(1);
        verify(imagenRepository).deleteAllById(List.of(UUID_B + ".png"));
    }

    @Test
    void limpiarHuerfanas_sinCandidatas() {
        when(imagenRepository.findNombresSubidosAntesDe(any(Instant.class))).thenReturn(List.of());

        assertThat(almacen.limpiarHuerfanas(Set.of(), Duration.ofHours(24))).isZero();

        verify(imagenRepository, never()).deleteAllById(any());
    }
}
