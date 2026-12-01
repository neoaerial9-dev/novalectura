package com.novalectura.api.service;

import com.novalectura.api.dto.CarritoResponse;
import com.novalectura.api.exception.RecursoNoEncontradoException;
import com.novalectura.api.model.*;
import com.novalectura.api.repository.CarritoRepository;
import com.novalectura.api.repository.LibroRepository;
import com.novalectura.api.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CarritoServiceTest {

    private static final String CORREO = "ana@mail.com";

    @Mock CarritoRepository carritoRepository;
    @Mock LibroRepository libroRepository;
    @Mock UsuarioRepository usuarioRepository;
    @InjectMocks CarritoService carritoService;

    private final Usuario usuario = Usuario.builder().id(1L).correo(CORREO).rol(Rol.CLIENTE).build();
    private Carrito carrito;

    @BeforeEach
    void preparar() {
        carrito = Carrito.builder().id(7L).usuario(usuario).build();
        lenient().when(usuarioRepository.findByCorreo(CORREO)).thenReturn(Optional.of(usuario));
        lenient().when(carritoRepository.findByUsuarioId(1L)).thenReturn(Optional.of(carrito));
    }

    private final Usuario otroVendedor = Usuario.builder().id(99L).correo("vendedor@mail.com").rol(Rol.CLIENTE).build();

    private Libro libro(Long id, String precio) {
        return Libro.builder().id(id).titulo("Libro " + id).precio(new BigDecimal(precio)).stock(5)
                .vendedor(otroVendedor).build();
    }

    @Test
    void obtenerCarrito_crearVacio() {
        when(carritoRepository.findByUsuarioId(1L)).thenReturn(Optional.empty());

        CarritoResponse respuesta = carritoService.obtenerCarrito(CORREO);

        assertThat(respuesta.items()).isEmpty();
        assertThat(respuesta.total()).isEqualByComparingTo("0");
        verify(carritoRepository).save(any(Carrito.class));
    }

    @Test
    void agregarLibro_calculaTotal() {
        when(libroRepository.findByIdAndActivoTrue(10L)).thenReturn(Optional.of(libro(10L, "20.00")));

        CarritoResponse respuesta = carritoService.agregarLibro(CORREO, 10L, 2);

        assertThat(respuesta.items()).hasSize(1);
        assertThat(respuesta.items().getFirst().cantidad()).isEqualTo(2);
        assertThat(respuesta.total()).isEqualByComparingTo("40.00");
        verify(carritoRepository).save(carrito);
    }

    @Test
    void agregarLibro_sumaCantidad() {
        Libro libro = libro(10L, "20.00");
        carrito.agregarDetalle(DetalleCarrito.builder().libro(libro).cantidad(1).build());
        when(libroRepository.findByIdAndActivoTrue(10L)).thenReturn(Optional.of(libro));

        CarritoResponse respuesta = carritoService.agregarLibro(CORREO, 10L, 2);

        assertThat(respuesta.items()).hasSize(1);
        assertThat(respuesta.items().getFirst().cantidad()).isEqualTo(3);
    }

    @Test
    void agregarLibro_libroInexistenteOInactivo_lanzaNoEncontrado() {
        when(libroRepository.findByIdAndActivoTrue(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> carritoService.agregarLibro(CORREO, 10L, 1))
                .isInstanceOf(RecursoNoEncontradoException.class);
    }

    @Test
    void actualizarCantidad_cambiaCantidad() {
        Libro libro = libro(10L, "20.00");
        carrito.agregarDetalle(DetalleCarrito.builder().libro(libro).cantidad(1).build());

        CarritoResponse respuesta = carritoService.actualizarCantidad(CORREO, 10L, 4);

        assertThat(respuesta.items().getFirst().cantidad()).isEqualTo(4);
        assertThat(respuesta.total()).isEqualByComparingTo("80.00");
    }

    @Test
    void eliminarLibro_quitaElItem() {
        carrito.agregarDetalle(DetalleCarrito.builder().libro(libro(10L, "20.00")).cantidad(1).build());
        carrito.agregarDetalle(DetalleCarrito.builder().libro(libro(11L, "10.00")).cantidad(1).build());

        CarritoResponse respuesta = carritoService.eliminarLibro(CORREO, 10L);

        assertThat(respuesta.items()).hasSize(1);
        assertThat(respuesta.items().getFirst().libroId()).isEqualTo(11L);
    }

    @Test
    void vaciar_quitaItems() {
        carrito.agregarDetalle(DetalleCarrito.builder().libro(libro(10L, "20.00")).cantidad(1).build());

        carritoService.vaciar(CORREO);

        assertThat(carrito.getDetalles()).isEmpty();
        verify(carritoRepository).save(carrito);
    }
}
