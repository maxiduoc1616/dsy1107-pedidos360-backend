package cl.duoc.dsy1107.catalogoapi.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cl.duoc.dsy1107.catalogoapi.config.JwtAuthorityConverter;
import cl.duoc.dsy1107.catalogoapi.model.Producto;
import cl.duoc.dsy1107.catalogoapi.repository.ProductoRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CatalogoTests {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    ProductoRepository repository;

    Producto pizza;
    Producto hamburguesa;

    @BeforeEach
    void catalogo() {
        repository.deleteAll();
        pizza = repository.save(new Producto("Pizza", new BigDecimal("12990"), 5));
        hamburguesa = repository.save(new Producto("Hamburguesa", new BigDecimal("8990"), 10));
    }

    // Token con los mismos claims que emite Entra ID, convertido con el converter real.
    private static JwtRequestPostProcessor usuario(String rol) {
        return jwt().jwt(j -> j.claim("preferred_username", rol.toLowerCase() + "@p360.cl")
                        .claim("scp", "Pedidos.Read")
                        .claim("roles", List.of(rol)))
                .authorities(new JwtAuthorityConverter());
    }

    private static String movimiento(long productoId, int cantidad) {
        return "{\"productoId\":" + productoId + ",\"cantidad\":" + cantidad + "}";
    }

    // --- Seguridad ---

    @Test
    void sinTokenDevuelve401() throws Exception {
        mockMvc.perform(get("/api/catalog/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void sinScopeDevuelve403() throws Exception {
        mockMvc.perform(get("/api/catalog/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_Admin"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void clienteConsultaCatalogo() throws Exception {
        mockMvc.perform(get("/api/catalog/products").with(usuario("Cliente")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nombre").value("Hamburguesa"));
        mockMvc.perform(get("/api/catalog/products/{id}", pizza.getId()).with(usuario("Cliente")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.precio").value(12990))
                .andExpect(jsonPath("$.stock").value(5));
    }

    @Test
    void productoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(get("/api/catalog/products/{id}", 9999).with(usuario("Cliente")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // --- Mantenimiento de productos ---

    @Test
    void soloAdminCreaProductos() throws Exception {
        String body = "{\"nombre\":\"Ensalada César\",\"precio\":29990,\"stock\":15}";
        mockMvc.perform(post("/api/catalog/products").with(usuario("Operador"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/catalog/products").with(usuario("Admin"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.stock").value(15));
    }

    @Test
    void adminEditaPrecioYStock() throws Exception {
        mockMvc.perform(put("/api/catalog/products/{id}", hamburguesa.getId()).with(usuario("Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Hamburguesa doble\",\"precio\":25000,\"stock\":40}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Hamburguesa doble"))
                .andExpect(jsonPath("$.stock").value(40));
    }

    @Test
    void clienteNoEditaProductos() throws Exception {
        mockMvc.perform(put("/api/catalog/products/{id}", hamburguesa.getId()).with(usuario("Cliente"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Hamburguesa\",\"precio\":1,\"stock\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void precioYStockInvalidosDevuelven400() throws Exception {
        mockMvc.perform(post("/api/catalog/products").with(usuario("Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"\",\"precio\":-1,\"stock\":-5}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // --- Stock (contrato usado por pedidos-api) ---

    @Test
    void operadorDescuentaStock() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/descontar").with(usuario("Operador"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(pizza.getId(), 2) + ","
                                + movimiento(hamburguesa.getId(), 3) + "]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/catalog/products/{id}", pizza.getId()).with(usuario("Operador")))
                .andExpect(jsonPath("$.stock").value(3));
        mockMvc.perform(get("/api/catalog/products/{id}", hamburguesa.getId()).with(usuario("Operador")))
                .andExpect(jsonPath("$.stock").value(7));
    }

    @Test
    void sinStockSuficienteNoDescuentaNinguno() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/descontar").with(usuario("Operador"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(hamburguesa.getId(), 3) + ","
                                + movimiento(pizza.getId(), 6) + "]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.mensaje").value(org.hamcrest.Matchers.containsString("Pizza")));
        // Todo o nada: la hamburguesa tampoco se descontó.
        mockMvc.perform(get("/api/catalog/products/{id}", hamburguesa.getId()).with(usuario("Operador")))
                .andExpect(jsonPath("$.stock").value(10));
    }

    @Test
    void lineasRepetidasSeSumanAntesDeValidar() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/descontar").with(usuario("Operador"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(pizza.getId(), 3) + ","
                                + movimiento(pizza.getId(), 3) + "]}"))
                .andExpect(status().isConflict());
    }

    @Test
    void descontarProductoInexistenteDevuelve404() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/descontar").with(usuario("Operador"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(9999, 1) + "]}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void clienteNoMueveStock() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/descontar").with(usuario("Cliente"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(hamburguesa.getId(), 1) + "]}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void reponerDevuelveStock() throws Exception {
        mockMvc.perform(post("/api/catalog/stock/reponer").with(usuario("Admin"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[" + movimiento(pizza.getId(), 4) + "]}"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/catalog/products/{id}", pizza.getId()).with(usuario("Admin")))
                .andExpect(jsonPath("$.stock").value(9));
    }
}
