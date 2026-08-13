package com.pulse.users.repository;

import com.pulse.users.domain.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface UserRoleRepository extends JpaRepository<UserRole, UUID> {

    /**
     * Rolet e një përdoruesi të vetëm — për kyçjen.
     * JOIN FETCH mbi role dhe location: të dyja lexohen bashkë,
     * sepse të dyja hyjnë si claim-e në token.
     */
    @Query("""
           select ur from UserRole ur
           join fetch ur.role
           left join fetch ur.location
           where ur.user.id = :userId
           """)
    List<UserRole> findByUserId(@Param("userId") UUID userId);

    /**
     * Rolet e të gjithë përdoruesve me NJË query — për listën e stafit.
     * Parametri lidhet (:userIds), nuk ngjitet në tekst.
     */
    @Query("""
           select ur from UserRole ur
           join fetch ur.role
           where ur.user.id in :userIds
           """)
    List<UserRole> findAllByUserIds(@Param("userIds") Collection<UUID> userIds);
}