package pe.com.pevisa.repuesto.seguridad;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import pe.com.pevisa.repuesto.model.Rol;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Traduce los roles de Keycloak a autoridades de Spring Security.
 *
 * Keycloak no pone los roles en un claim "roles" (como hacía nuestro token de SB-08) sino anidados:
 *
 *     "realm_access": { "roles": ["ALMACEN"] }
 *
 * El convertidor por defecto de Spring no sabe leer ese formato: sin esta clase, ningún usuario
 * tendría roles y todo respondería 403.
 *
 * Solo se aceptan los roles de negocio del enum Rol. Un realm creado desde la consola agrega otros
 * por defecto (default-roles-pevisa, offline_access, uma_authorization); filtrarlos evita que un rol
 * que nadie revisó termine concediendo algo por coincidencia de nombre.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final Set<String> ROLES_DE_NEGOCIO =
            Arrays.stream(Rol.values()).map(Enum::name).collect(Collectors.toUnmodifiableSet());

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .filter(ROLES_DE_NEGOCIO::contains)
                .map(rol -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + rol))
                .toList();
    }
}
