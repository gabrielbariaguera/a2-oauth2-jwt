package br.com.socialconnect.api.auth.model;

/**
 * Perfis de acesso (Roles) da SocialConnect API.
 * <ul>
 *     <li><b>ADMIN</b>: Acesso total, incluindo exclusão de registros sensíveis (beneficiários, doações, produtos).</li>
 *     <li><b>COORDENADOR</b>: Gestão completa de cadastros e atualizações (POST, PUT, PATCH), sem permissão de exclusão definitiva.</li>
 *     <li><b>VOLUNTARIO</b>: Consulta e registro operacional (GET, POST), sem permissão para exclusão ou substituição global.</li>
 * </ul>
 */
public enum RoleUsuario {
    ADMIN,
    COORDENADOR,
    VOLUNTARIO
}
