package cl.duoc.dsy1107.catalogoapi.config;

import cl.duoc.dsy1107.catalogoapi.model.Producto;
import cl.duoc.dsy1107.catalogoapi.repository.ProductoRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataSeeder {

    // Productos iniciales para la demo; solo se cargan si el catálogo está vacío.
    @Bean
    CommandLineRunner cargarCatalogo(ProductoRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                repository.saveAll(List.of(
                        new Producto("Pizza napolitana", new BigDecimal("12990"), 40),
                        new Producto("Hamburguesa clásica", new BigDecimal("8990"), 60),
                        new Producto("Ensalada César", new BigDecimal("6990"), 35),
                        new Producto("Papas fritas", new BigDecimal("3490"), 80),
                        new Producto("Bebida 500 ml", new BigDecimal("1990"), 120)));
            }
        };
    }
}
