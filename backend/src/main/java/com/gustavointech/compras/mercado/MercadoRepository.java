package com.gustavointech.compras.mercado;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MercadoRepository extends JpaRepository<Mercado, Long> {

  Optional<Mercado> findByCnpj(String cnpj);

  // O mercado é um dado compartilhado entre usuários; por isso só vale um onde o
  // usuário já tem nota.
  // Sem isso, dava para descobrir os nomes de lojas de outros usuários
  // experimentando ids.
  @Query("""
      select m from Mercado m
      where m.id = :mercadoId
        and exists (select 1 from Nota n where n.mercado = m and n.usuario.id = :usuarioId)
      """)
  Optional<Mercado> buscarDoUsuario(@Param("mercadoId") Long mercadoId, @Param("usuarioId") Long usuarioId);
}