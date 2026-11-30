package co.edu.unicauca.contratacionvri.seguridad;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.contratacionvri.comun.utilidades.Textos;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.Rol;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.modelos.UsuarioEntity;
import co.edu.unicauca.contratacionvri.usuario.accesoADatos.repositorios.UsuarioRepositorio;
import lombok.RequiredArgsConstructor;

/**
 * Sin usuarios nadie podría entrar a crearlos. Al arrancar, crea el ADMIN de
 * {@code vri.auth.admin-inicial} (variable VRI_ADMIN_INICIAL) si ese correo no existe. Si ya existe no lo
 * toca: ni le cambia el rol ni lo reactiva. Vacío = no hace nada (pruebas).
 */
@Component
@RequiredArgsConstructor
public class AdminInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInicial.class);

    private final UsuarioRepositorio repositorio;

    @Value("${vri.auth.admin-inicial:}")
    private String correo;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        String limpio = Textos.limpiarCorreo(correo);
        if (limpio == null || repositorio.existsByCorreo(limpio)) {
            return;
        }
        if (!limpio.matches(Textos.PATRON_CORREO_UNICAUCA)) {
            throw new IllegalStateException("vri.auth.admin-inicial (" + limpio + ") debe ser un correo @unicauca.edu.co");
        }
        UsuarioEntity admin = new UsuarioEntity();
        admin.setCorreo(limpio);
        admin.setNombre("Administrador");
        admin.setRol(Rol.ADMIN);
        admin.setActivo(true);
        repositorio.save(admin);
        log.info("Se creó el administrador inicial {}", limpio);
    }
}
