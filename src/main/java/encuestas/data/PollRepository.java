package encuestas.data;

import encuestas.model.Poll;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

/**
 * Acceso a datos de encuestas. Las escrituras filtran también por el dueño para que
 * nadie pueda editar o borrar encuestas ajenas manipulando el id.
 */
public class PollRepository {

    private static final String COLUMNS = "p_key, p_title, p_description, p_position, p_user_key";

    private final DataSource dataSource;

    public PollRepository(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /** Página de encuestas del usuario, ordenadas por posición. */
    public PagedResult<Poll> getPolls(int userId, int page, int pageSize) {
        int safeSize = PagedResult.normalizePageSize(pageSize);
        List<Poll> polls = new ArrayList<>();
        try (Connection connection = dataSource.getConnection()) {
            long total;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(*) FROM a_polls WHERE p_user_key=?")) {
                statement.setInt(1, userId);
                try (ResultSet rs = statement.executeQuery()) {
                    total = rs.next() ? rs.getLong(1) : 0;
                }
            }
            int safePage = PagedResult.normalizePage(page, safeSize, total);
            try (PreparedStatement statement = connection.prepareStatement("SELECT " + COLUMNS
                    + " FROM a_polls WHERE p_user_key=? ORDER BY p_position ASC, p_key ASC LIMIT ? OFFSET ?")) {
                statement.setInt(1, userId);
                statement.setInt(2, safeSize);
                statement.setInt(3, (safePage - 1) * safeSize);
                try (ResultSet rs = statement.executeQuery()) {
                    while (rs.next()) {
                        polls.add(mapPoll(rs));
                    }
                }
            }
            return new PagedResult<>(polls, safePage, safeSize, total);
        } catch (SQLException e) {
            throw new IllegalStateException("Error al consultar las encuestas", e);
        }
    }

    /** Encuesta por id restringida a su dueño (para editar/borrar/ver respuestas). */
    public Poll getPoll(int userId, int pollId) {
        String sql = "SELECT " + COLUMNS + " FROM a_polls WHERE p_user_key=? AND p_key=?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, pollId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? mapPoll(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error al consultar la encuesta", e);
        }
    }

    /** Encuesta por id sin restricción de dueño (para responderla). */
    public Poll getPollById(int pollId) {
        String sql = "SELECT " + COLUMNS + " FROM a_polls WHERE p_key=?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, pollId);
            try (ResultSet rs = statement.executeQuery()) {
                return rs.next() ? mapPoll(rs) : null;
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Error al consultar la encuesta", e);
        }
    }

    public boolean addPoll(Poll poll) {
        String sql = "INSERT INTO a_polls(p_title, p_description, p_position, p_user_key) VALUES(?,?,?,?)";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, poll.getTitle());
            statement.setString(2, poll.getDescription());
            statement.setInt(3, poll.getPosition());
            statement.setInt(4, poll.getUserId());
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Error al guardar la encuesta", e);
        }
    }

    public boolean updatePoll(Poll poll) {
        String sql = "UPDATE a_polls SET p_title=?, p_description=?, p_position=? WHERE p_key=? AND p_user_key=?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, poll.getTitle());
            statement.setString(2, poll.getDescription());
            statement.setInt(3, poll.getPosition());
            statement.setInt(4, poll.getId());
            statement.setInt(5, poll.getUserId());
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Error al actualizar la encuesta", e);
        }
    }

    public boolean deletePoll(int userId, int pollId) {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "DELETE FROM a_polls WHERE p_key=? AND p_user_key=?")) {
            statement.setInt(1, pollId);
            statement.setInt(2, userId);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException("Error al borrar la encuesta", e);
        }
    }

    private static Poll mapPoll(ResultSet rs) throws SQLException {
        Poll poll = new Poll();
        poll.setId(rs.getInt("p_key"));
        poll.setTitle(rs.getString("p_title"));
        poll.setDescription(rs.getString("p_description"));
        poll.setPosition(rs.getInt("p_position"));
        poll.setUserId(rs.getInt("p_user_key"));
        return poll;
    }
}
