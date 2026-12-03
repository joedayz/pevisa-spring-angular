package pe.com.pevisa.repuesto.seguridad;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Collection;
import java.util.List;

/**
 * TODO 5: Keycloak pone los roles en  "realm_access": { "roles": [...] }, no en "roles".
 *         Leer jwt.getClaimAsMap("realm_access"), tomar "roles", quedarse SOLO con los del enum Rol
 *         y devolverlos como "ROLE_" + rol.
 *         Pregunta: un realm creado desde la consola agrega default-roles-pevisa y offline_access.
 *         ¿Por qué filtrarlos?
 *         Primero: pedir un token a Keycloak y decodificarlo (ver la guía) para VER dónde están los roles.
 */
public class KeycloakRolesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        return List.of(); // TODO 5
    }
}
