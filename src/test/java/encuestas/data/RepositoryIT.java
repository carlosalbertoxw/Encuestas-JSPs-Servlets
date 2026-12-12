package encuestas.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import encuestas.infrastructure.BackgroundJobs;
import encuestas.infrastructure.MigrationRunner;
import encuestas.model.Answer;
import encuestas.model.Poll;
import encuestas.model.UserProfile;
import java.sql.SQLException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/**
 * Pruebas de integración de los repositorios contra un MySQL 8.4 real y efímero
 * (Testcontainers), con el esquema aplicado por las mismas migraciones que usa la
 * aplicación. Las ejecuta Failsafe en la fase {@code integration-test} (sufijo
 * {@code IT}, no {@code Test}); requieren Docker y sin él se omiten.
 */
@Testcontainers(disabledWithoutDocker = true)
class RepositoryIT {

    @Container
    private static final MySQLContainer MYSQL = new MySQLContainer("mysql:8.4")
            .withDatabaseName("encuestas")
            .withUsername("encuestas")
            .withPassword("encuestas");

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    private static Database database;
    private static UserRepository users;
    private static PollRepository polls;
    private static AnswerRepository answers;

    @BeforeAll
    static void setUp() {
        database = new Database(MYSQL.getHost(), MYSQL.getFirstMappedPort(),
                "encuestas", "encuestas", "encuestas");
        MigrationRunner.run(database.getDataSource());
        users = new UserRepository(database.getDataSource());
        polls = new PollRepository(database.getDataSource());
        answers = new AnswerRepository(database.getDataSource());
    }

    @AfterAll
    static void tearDown() {
        database.close();
    }

    private static UserProfile newUser() {
        String email = "usuario" + SEQUENCE.incrementAndGet() + "@pruebas.dev";
        assertEquals(RepositoryResult.SUCCESS,
                users.createUser(email, "hash", UUID.randomUUID().toString()));
        UserProfile profile = users.getProfileByEmail(email);
        assertNotNull(profile);
        return profile;
    }

    private static Poll newPoll(int userId) {
        Poll poll = new Poll();
        poll.setTitle("Título");
        poll.setDescription("Descripción");
        poll.setPosition(1);
        poll.setUserId(userId);
        assertTrue(polls.addPoll(poll));
        java.util.List<Poll> items = polls.getPolls(userId, 1, 100).getItems();
        return items.get(items.size() - 1);
    }

    @Test
    void createUserGeneratesProfileAndRejectsDuplicateEmail() {
        UserProfile profile = newUser();
        assertEquals("usuario" + profile.getUser().getId(), profile.getUserName());
        assertFalse(profile.getUser().isEmailConfirmed());
        assertEquals(RepositoryResult.DUPLICATE,
                users.createUser(profile.getUser().getEmail(), "otro", UUID.randomUUID().toString()));
    }

    @Test
    void confirmEmailIsPersisted() {
        UserProfile profile = newUser();
        assertEquals(RepositoryResult.SUCCESS, users.confirmEmail(profile.getUser().getId()));
        assertTrue(users.getUser(profile.getUser().getId()).isEmailConfirmed());
    }

    @Test
    void updateUserNameDetectsDuplicates() {
        UserProfile first = newUser();
        UserProfile second = newUser();
        assertEquals(RepositoryResult.SUCCESS,
                users.updateUserName(first.getUser().getId(), "nombre-unico-" + first.getUser().getId()));
        assertEquals(RepositoryResult.DUPLICATE,
                users.updateUserName(second.getUser().getId(), "nombre-unico-" + first.getUser().getId()));
        assertNotNull(users.getProfileByUserName("nombre-unico-" + first.getUser().getId()));
    }

    @Test
    void changePasswordRotatesSecurityStamp() {
        UserProfile profile = newUser();
        String before = users.getSecurityStamp(profile.getUser().getId());
        assertEquals(RepositoryResult.SUCCESS,
                users.changePassword(profile.getUser().getId(), "nuevo-hash", UUID.randomUUID().toString()));
        assertNotEquals(before, users.getSecurityStamp(profile.getUser().getId()));
    }

    @Test
    void pollWritesAreScopedToOwner() {
        UserProfile owner = newUser();
        UserProfile intruder = newUser();
        Poll poll = newPoll(owner.getUser().getId());

        assertNull(polls.getPoll(intruder.getUser().getId(), poll.getId()));
        poll.setUserId(intruder.getUser().getId());
        assertFalse(polls.updatePoll(poll));
        assertFalse(polls.deletePoll(intruder.getUser().getId(), poll.getId()));

        poll.setUserId(owner.getUser().getId());
        poll.setTitle("Actualizado");
        assertTrue(polls.updatePoll(poll));
        assertEquals("Actualizado", polls.getPollById(poll.getId()).getTitle());
        assertTrue(polls.deletePoll(owner.getUser().getId(), poll.getId()));
        assertNull(polls.getPollById(poll.getId()));
    }

    @Test
    void answersAreUniquePerUserAndPaginated() {
        UserProfile owner = newUser();
        Poll poll = newPoll(owner.getUser().getId());

        // 12 usuarios responden una vez cada uno; el segundo intento del primero es duplicado.
        UserProfile first = null;
        for (int i = 0; i < 12; i++) {
            UserProfile responder = newUser();
            if (first == null) {
                first = responder;
            }
            Answer answer = new Answer();
            answer.setStars(1 + i % 5);
            answer.setComment("Comentario " + i);
            answer.setPollId(poll.getId());
            answer.setUserId(responder.getUser().getId());
            assertEquals(RepositoryResult.SUCCESS, answers.addAnswer(answer));
        }
        Answer duplicate = new Answer();
        duplicate.setStars(5);
        duplicate.setComment("");
        duplicate.setPollId(poll.getId());
        duplicate.setUserId(first.getUser().getId());
        assertEquals(RepositoryResult.DUPLICATE, answers.addAnswer(duplicate));

        PagedResult<Answer> page1 = answers.getAnswersForPoll(poll.getId(), 1, 10);
        assertEquals(12, page1.getTotalCount());
        assertEquals(10, page1.getItems().size());
        assertEquals(2, page1.getTotalPages());
        assertFalse(page1.isHasPrevious());
        assertTrue(page1.isHasNext());
        assertNotNull(page1.getItems().get(0).getUserName());

        PagedResult<Answer> page2 = answers.getAnswersForPoll(poll.getId(), 2, 10);
        assertEquals(2, page2.getItems().size());
        assertTrue(page2.isHasPrevious());
        assertFalse(page2.isHasNext());

        // Una página posterior a la última devuelve la última; el resumen cuenta todas las respuestas.
        assertEquals(2, answers.getAnswersForPoll(poll.getId(), Integer.MAX_VALUE, 10).getPage());
        AnswerSummary summary = answers.getSummaryForPoll(poll.getId());
        assertEquals(12, summary.getTotalCount());
        assertEquals(List.of(2L, 2L, 2L, 3L, 3L), summary.getCounts().stream().map(AnswerSummary.StarCount::count).toList());
        assertEquals(2.75, summary.getAverage());
    }

    @Test
    void deleteAccountCascadesToPollsAndAnswers() {
        UserProfile owner = newUser();
        UserProfile responder = newUser();
        Poll poll = newPoll(owner.getUser().getId());
        Answer answer = new Answer();
        answer.setStars(4);
        answer.setComment("Se borrará en cascada");
        answer.setPollId(poll.getId());
        answer.setUserId(responder.getUser().getId());
        assertEquals(RepositoryResult.SUCCESS, answers.addAnswer(answer));

        assertEquals(RepositoryResult.SUCCESS, users.deleteAccount(owner.getUser().getId()));
        assertNull(users.getUser(owner.getUser().getId()));
        assertNull(polls.getPollById(poll.getId()));
        assertEquals(0, answers.getAnswersForPoll(poll.getId(), 1, 10).getTotalCount());
    }

    @Test
    void pollsArePaginatedByPosition() {
        int userId = newUser().getUser().getId();
        for (int position = 12; position >= 1; position--) {
            Poll poll = new Poll();
            poll.setTitle("t" + position);
            poll.setDescription("d");
            poll.setPosition(position);
            poll.setUserId(userId);
            assertTrue(polls.addPoll(poll));
        }

        PagedResult<Poll> second = polls.getPolls(userId, 2, 10);

        assertEquals(12, second.getTotalCount());
        assertEquals(java.util.List.of(11, 12), second.getItems().stream().map(Poll::getPosition).toList());
    }

    @Test
    void pendingEmailIsOnlyAppliedWhenConfirmed() {
        UserProfile profile = newUser();
        int userId = profile.getUser().getId();
        String oldEmail = profile.getUser().getEmail();
        String newEmail = "nuevo" + SEQUENCE.incrementAndGet() + "@pruebas.dev";

        assertEquals(RepositoryResult.SUCCESS, users.setPendingEmail(userId, newEmail));
        assertEquals(oldEmail, users.getUser(userId).getEmail());
        assertEquals(newEmail, users.getUser(userId).getPendingEmail());

        // Un enlace para otra dirección (p. ej. de una solicitud anterior) no aplica nada.
        assertEquals(RepositoryResult.NOT_FOUND, users.confirmEmailChange(userId, "otro@pruebas.dev", "sello-2"));
        assertEquals(RepositoryResult.SUCCESS, users.confirmEmailChange(userId, newEmail, "sello-2"));

        assertEquals(newEmail, users.getUser(userId).getEmail());
        assertNull(users.getUser(userId).getPendingEmail());
        assertTrue(users.getUser(userId).isEmailConfirmed());
        assertEquals("sello-2", users.getSecurityStamp(userId));
    }

    @Test
    void confirmingAnEmailUsedByAnotherAccountReturnsDuplicate() {
        String taken = newUser().getUser().getEmail();
        int userId = newUser().getUser().getId();
        users.setPendingEmail(userId, taken);

        assertEquals(RepositoryResult.DUPLICATE, users.confirmEmailChange(userId, taken, "s2"));
    }

    @Test
    void attemptCountersIncrementAndReset() {
        DbAttemptCounterStore store = new DbAttemptCounterStore(database.getDataSource());
        Duration window = Duration.ofMinutes(1);
        assertEquals(1, store.increment("prueba:contador", window));
        assertEquals(2, store.increment("prueba:contador", window));
        store.reset("prueba:contador");
        assertEquals(1, store.increment("prueba:contador", window));
    }

    @Test
    void databaseErrorsAreNotMistakenForMissingData() {
        Database closed = new Database(MYSQL.getHost(), MYSQL.getFirstMappedPort(),
                "encuestas", "encuestas", "encuestas");
        closed.close();
        // Si devolviera null, el filtro del sello de seguridad cerraría la sesión del usuario.
        assertThrows(IllegalStateException.class, () -> new UserRepository(closed.getDataSource()).getSecurityStamp(1));
        assertThrows(IllegalStateException.class, () -> new PollRepository(closed.getDataSource()).getPolls(1, 1, 10));
    }

    @Test
    void stoppingWaitsForTheEmailBeingSent() throws Exception {
        EmailOutbox outbox = new EmailOutbox(database.getDataSource());
        outbox.enqueue("outbox-apagado@pruebas.dev", "Asunto", "<p>Hola</p>");
        CountDownLatch sending = new CountDownLatch(1);
        List<String> sent = new CopyOnWriteArrayList<>();
        BackgroundJobs jobs = new BackgroundJobs(outbox, (to, subject, body) -> {
            sending.countDown();
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                throw new IllegalStateException("Envío interrumpido", e);
            }
            sent.add(to);
        }, database.getDataSource());

        jobs.start();
        assertTrue(sending.await(10, TimeUnit.SECONDS));
        jobs.stop();

        // Salió una vez y quedó borrado: al volver a arrancar no se repite.
        assertEquals(1, Collections.frequency(sent, "outbox-apagado@pruebas.dev"));
        while (outbox.dispatchNext((to, subject, body) -> sent.add(to))) {
            // Vacía la bandeja.
        }
        assertEquals(1, Collections.frequency(sent, "outbox-apagado@pruebas.dev"));
    }

    @Test
    void outboxSendsAndDeletesOrReschedulesOnFailure() throws SQLException {
        EmailOutbox outbox = new EmailOutbox(database.getDataSource());
        List<String> sent = new ArrayList<>();
        outbox.enqueue("outbox-ok@pruebas.dev", "Asunto", "<p>Hola</p>");
        while (outbox.dispatchNext((to, subject, body) -> sent.add(to))) {
            // Vacía la bandeja.
        }
        assertTrue(sent.contains("outbox-ok@pruebas.dev"));

        outbox.enqueue("outbox-falla@pruebas.dev", "Asunto", "<p>Hola</p>");
        outbox.dispatchNext((to, subject, body) -> {
            throw new IllegalStateException("SMTP no disponible");
        });
        // Reprogramado para más tarde: el siguiente envío no lo vuelve a intentar enseguida.
        assertFalse(outbox.dispatchNext((to, subject, body) -> sent.add(to)));
        assertFalse(sent.contains("outbox-falla@pruebas.dev"));
        assertEquals(Duration.ofSeconds(30), EmailOutbox.backoff(1));
        assertEquals(Duration.ofHours(1), EmailOutbox.backoff(20));
    }
}
