/**
 * Copyright since 2026 Mifos Initiative
 *
 * <p>This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0. If a copy
 * of the MPL was not distributed with this file, You can obtain one at http://mozilla.org/MPL/2.0/.
 */
package org.apache.fineract.selfservice.registration.existingclient;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.wait.strategy.Wait;

/** The client queries run against the columns that Apache Fineract really has. */
class ExistingClientLookupRepositoryIntegrationTest {

  private static final LocalDate DATE = LocalDate.of(2015, 3, 10);

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void findsAPersonAndAnEntityWithTheirReferenceDate(boolean mariaDb) {
    try (GenericContainer<?> database = newDatabase(mariaDb)) {
      database.start();
      final JdbcTemplate jdbc = new JdbcTemplate(dataSource(database));
      createTables(jdbc);
      jdbc.update(
          "INSERT INTO m_client VALUES (1, '000000001', 'pers900101hneabc01', 1, 300, 'Ana Ruiz',"
              + " 'Ana', NULL, 'Ruiz', NULL, 'ana@example.org', NULL, ?)",
          DATE);
      jdbc.update(
          "INSERT INTO m_client VALUES (2, '000000002', 'ENT150310A23', 2, 300, 'Comercial SA',"
              + " NULL, NULL, NULL, 'Comercial SA', NULL, '5512345678', ?)",
          DATE);
      final var repository = new ExistingClientLookupRepository(jdbc);

      final var person =
          repository.findClient("PERS900101HNEABC01", List.of("1", "000000001")).orElseThrow();
      final var entity = repository.findClient("ENT150310A23", List.of("000000002")).orElseThrow();

      assertThat(person.isEntity()).isFalse();
      assertThat(person.referenceDate()).isEqualTo(DATE);
      assertThat(entity.isEntity()).isTrue();
      assertThat(entity.referenceDate()).isEqualTo(DATE);
      assertThat(repository.findClientById(2L)).contains(entity);
      assertThat(repository.findClient("ENT150310A23", List.of("000000001"))).isEmpty();
    }
  }

  /** MX-842: a person is found by any active identifier of the client with that account number. */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void findsAPersonByAnActiveIdentifier(boolean mariaDb) {
    try (GenericContainer<?> database = newDatabase(mariaDb)) {
      database.start();
      final JdbcTemplate jdbc = new JdbcTemplate(dataSource(database));
      createTables(jdbc);
      insertClient(jdbc, 1, "000000001", null, 1);
      insertClient(jdbc, 2, "000000002", "OTHER-PERSON 01", null);
      insertClient(jdbc, 3, "000000003", "ENT150310A23", 2);
      insertIdentifier(jdbc, 1, "g1234-5678 ", 200);
      insertIdentifier(jdbc, 1, "PERS900101HNEABC01", 200);
      insertIdentifier(jdbc, 1, "OLD7654321", 100);
      insertIdentifier(jdbc, 2, "1234567890123", 200);
      insertIdentifier(jdbc, 3, "REP900101HNEABC01", 200);
      final var repository = new ExistingClientLookupRepository(jdbc);

      assertThat(repository.findClient("G12345678", List.of("1", "000000001")))
          .hasValueSatisfying(client -> assertThat(client.clientId()).isEqualTo(1L));
      assertThat(repository.findClient("PERS900101HNEABC01", List.of("000000001"))).isPresent();
      // no legal form on file: a person; the external id also ignores spaces and hyphens
      assertThat(repository.findClient("1234567890123", List.of("000000002"))).isPresent();
      assertThat(repository.findClient("OTHERPERSON01", List.of("000000002"))).isPresent();

      // inactive, of another client, part of an identifier, or of an entity
      assertThat(repository.findClient("OLD7654321", List.of("000000001"))).isEmpty();
      assertThat(repository.findClient("G12345678", List.of("000000002"))).isEmpty();
      assertThat(repository.findClient("G1234567", List.of("000000001"))).isEmpty();
      assertThat(repository.findClient("REP900101HNEABC01", List.of("000000003"))).isEmpty();
    }
  }

  /** Only the columns the queries read, as Fineract names them. */
  private static void createTables(JdbcTemplate jdbc) {
    jdbc.execute(
        "CREATE TABLE m_client (id BIGINT PRIMARY KEY, account_no VARCHAR(20),"
            + " external_id VARCHAR(100), legal_form_enum INT, status_enum INT,"
            + " display_name VARCHAR(160), firstname VARCHAR(50), middlename VARCHAR(50),"
            + " lastname VARCHAR(50), fullname VARCHAR(160), email_address VARCHAR(150),"
            + " mobile_no VARCHAR(50), date_of_birth DATE)");
    jdbc.execute(
        "CREATE TABLE m_client_identifier (client_id BIGINT NOT NULL,"
            + " document_key VARCHAR(50) NOT NULL, status INT NOT NULL)");
  }

  private static void insertClient(
      JdbcTemplate jdbc, long id, String accountNumber, String externalId, Integer legalForm) {
    jdbc.update(
        "INSERT INTO m_client (id, account_no, external_id, legal_form_enum, status_enum)"
            + " VALUES (?, ?, ?, ?, 300)",
        id,
        accountNumber,
        externalId,
        legalForm);
  }

  private static void insertIdentifier(JdbcTemplate jdbc, long clientId, String key, int status) {
    jdbc.update("INSERT INTO m_client_identifier VALUES (?, ?, ?)", clientId, key, status);
  }

  private static GenericContainer<?> newDatabase(boolean mariaDb) {
    return mariaDb
        ? new GenericContainer<>("mariadb:11.4")
            .withEnv("MARIADB_ROOT_PASSWORD", "test")
            .withEnv("MARIADB_DATABASE", "test")
            .withExposedPorts(3306)
            .waitingFor(Wait.forLogMessage(".*ready for connections.*\\n", 2))
        : new PostgreSQLContainer<>("postgres:15-alpine");
  }

  private static DriverManagerDataSource dataSource(GenericContainer<?> database) {
    return database instanceof PostgreSQLContainer<?> postgres
        ? new DriverManagerDataSource(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
        : new DriverManagerDataSource(
            "jdbc:mariadb://" + database.getHost() + ":" + database.getMappedPort(3306) + "/test",
            "root",
            "test");
  }
}
