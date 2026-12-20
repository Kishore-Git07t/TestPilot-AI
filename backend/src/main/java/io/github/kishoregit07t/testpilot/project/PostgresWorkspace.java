package io.github.kishoregit07t.testpilot.project;

import io.github.kishoregit07t.testpilot.execution.Run;
import io.github.kishoregit07t.testpilot.execution.RunRepository;
import io.github.kishoregit07t.testpilot.planning.Planner.Scenario;
import io.github.kishoregit07t.testpilot.spec.Contract;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Optional single-owner workspace. No connection is opened in the default session mode. */
@Component
@Primary
@Profile("postgres")
public class PostgresWorkspace extends Projects implements RunRepository {
    private final JsonMapper json = new JsonMapper();
    private final String url;
    private final String user;
    private final String password;

    public PostgresWorkspace(Environment env) {
        int port = env.getProperty("TESTPILOT_PG_PORT", Integer.class, 5432);
        url = "jdbc:postgresql://127.0.0.1:" + port + "/testpilot?connectTimeout=3&socketTimeout=8";
        user = env.getRequiredProperty("TESTPILOT_PG_USER");
        password = env.getRequiredProperty("TESTPILOT_PG_PASSWORD");
        if (env.getRequiredProperty("TESTPILOT_ACCESS_KEY").length() < 32) throw new IllegalStateException();
        update("CREATE TABLE IF NOT EXISTS tp_projects (id uuid PRIMARY KEY, data jsonb NOT NULL, created timestamptz DEFAULT now())");
        update("CREATE TABLE IF NOT EXISTS tp_runs (id uuid PRIMARY KEY, project uuid REFERENCES tp_projects(id) ON DELETE CASCADE, data jsonb NOT NULL, created timestamptz DEFAULT now())");
    }

    private int update(String sql, Object... args) {
        try (var db = DriverManager.getConnection(url, user, password); var stmt = db.prepareStatement(sql)) {
            for (int i = 0; i < args.length; i++) stmt.setObject(i + 1, args[i]);
            return stmt.executeUpdate();
        } catch (SQLException ex) {
            throw new IllegalStateException("Local workspace write failed");
        }
    }

    private <T> List<T> query(Class<T> type, String sql, UUID... ids) {
        try (var db = DriverManager.getConnection(url, user, password); var stmt = db.prepareStatement(sql)) {
            for (int i = 0; i < ids.length; i++) stmt.setObject(i + 1, ids[i]);
            var rows = new ArrayList<T>();
            try (var result = stmt.executeQuery()) {
                while (result.next()) rows.add(json.readValue(result.getString(1), type));
            }
            return List.copyOf(rows);
        } catch (SQLException ex) {
            throw new IllegalStateException("Local workspace read failed");
        }
    }

    @Override public synchronized Project create(String name, Contract contract) {
        if (all().size() >= 12) throw new IllegalArgumentException();
        var project = newProject(name, contract);
        update("INSERT INTO tp_projects(id,data) VALUES (?,?::jsonb)", project.id(), json.writeValueAsString(project));
        return project;
    }

    @Override public Project get(UUID id) {
        return query(Project.class, "SELECT data FROM tp_projects WHERE id=?", id).getFirst();
    }

    @Override public List<Project> all() {
        return query(Project.class, "SELECT data FROM tp_projects ORDER BY created");
    }

    @Override public void delete(UUID id) {
        if (update("DELETE FROM tp_projects WHERE id=?", id) == 0) throw new NoSuchElementException();
    }

    @Override public Project planned(Project original, int operation, List<Scenario> scenarios) {
        var next = new Project(original.id(), original.name(), original.contract(), operation, List.copyOf(scenarios));
        if (update("UPDATE tp_projects SET data=?::jsonb WHERE id=? AND data=?::jsonb",
                json.writeValueAsString(next), original.id(), json.writeValueAsString(original)) != 1)
            throw new IllegalStateException();
        return next;
    }

    @Override public void save(Run run) {
        update("INSERT INTO tp_runs(id,project,data) VALUES (?,?,?::jsonb)", run.id(), run.projectId(),
                json.writeValueAsString(run));
    }

    @Override public Run get(UUID project, UUID id) {
        return query(Run.class, "SELECT data FROM tp_runs WHERE project=? AND id=?", project, id).getFirst();
    }

    @Override public List<Run> list(UUID project) {
        return query(Run.class, "SELECT data FROM tp_runs WHERE project=? ORDER BY created DESC LIMIT 100", project);
    }
}
