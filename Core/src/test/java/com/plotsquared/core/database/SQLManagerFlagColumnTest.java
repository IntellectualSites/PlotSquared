/*
 * PlotSquared, a land and world management plugin for Minecraft.
 * Copyright (C) IntellectualSites <https://intellectualsites.com>
 * Copyright (C) IntellectualSites team and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */
package com.plotsquared.core.database;

import com.plotsquared.core.configuration.file.YamlConfiguration;
import com.plotsquared.core.util.task.PlotSquaredTask;
import com.plotsquared.core.util.task.TaskManager;
import com.plotsquared.core.util.task.TaskTime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

/**
 * Tests how the column storing the flag values is created and updated, using a stubbed connection that records all statements.
 */
public class SQLManagerFlagColumnTest {

    private static final String ALTER = "ALTER TABLE `ps_plot_flags` MODIFY `value` TEXT "
            + "CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci";

    private final List<String> statements = new ArrayList<>();
    private TaskManager previousTaskManager;
    private boolean tablesExist = true;
    private boolean limitedColumn = true;
    private boolean alterFails = false;

    @BeforeEach
    public void setUp() {
        previousTaskManager = TaskManager.getPlatformImplementation();
        // The manager would process its queue on the current thread otherwise
        TaskManager.setPlatformImplementation(new NoOpTaskManager());
    }

    @AfterEach
    public void tearDown() {
        TaskManager.setPlatformImplementation(previousTaskManager);
    }

    @Test
    public void newMySQLTableUsesText() throws Exception {
        tablesExist = false;
        limitedColumn = false;
        createManager(mySQL());
        String create = statements.stream()
                .filter(sql -> sql.startsWith("CREATE TABLE IF NOT EXISTS `ps_plot_flags`"))
                .findFirst()
                .orElseThrow();
        Assertions.assertTrue(create.contains("`value` TEXT,"), create);
        Assertions.assertFalse(isAltered());
    }

    @Test
    public void limitedMySQLColumnIsChangedAndKeepsCharacterSet() throws Exception {
        createManager(mySQL());
        Assertions.assertEquals(1, statements.stream().filter(ALTER::equals).count(), statements::toString);
    }

    @Test
    public void changedMySQLColumnIsLeftAlone() throws Exception {
        limitedColumn = false;
        createManager(mySQL());
        Assertions.assertFalse(isAltered());
    }

    @Test
    public void lockTimeoutOnlyAppliesToTheChange() throws Exception {
        createManager(mySQL());
        assertLockTimeoutSurroundsChange();
    }

    @Test
    public void failedChangeDoesNotPreventStartup() {
        alterFails = true;
        Assertions.assertDoesNotThrow(() -> createManager(mySQL()));
        assertLockTimeoutSurroundsChange();
    }

    @Test
    public void sqliteIsNotChanged() throws Exception {
        createManager(new SQLite(new File("unused.db")) {
            @Override
            public Connection openConnection() {
                return connection();
            }
        });
        Assertions.assertTrue(statements.isEmpty(), statements::toString);
    }

    private void createManager(Database database) throws Exception {
        new SQLManager(database, "ps_", null, null, new YamlConfiguration());
    }

    private boolean isAltered() {
        return statements.stream().anyMatch(sql -> sql.startsWith("ALTER TABLE `ps_plot_flags`"));
    }

    private void assertLockTimeoutSurroundsChange() {
        int alter = statements.indexOf(ALTER);
        Assertions.assertTrue(alter > 0, statements::toString);
        Assertions.assertEquals("SET SESSION lock_wait_timeout = 10", statements.get(alter - 1));
        Assertions.assertEquals("SET SESSION lock_wait_timeout = DEFAULT", statements.get(alter + 1));
    }

    private Database mySQL() {
        return new MySQL("localhost", "3306", "plot_db", "root", "password") {
            @Override
            public Connection openConnection() {
                return connection();
            }
        };
    }

    private Connection connection() {
        return stub(Connection.class, (proxy, method, args) -> switch (method.getName()) {
            case "getMetaData" -> metaData();
            case "createStatement" -> statement(Statement.class);
            case "prepareStatement" -> {
                statements.add((String) args[0]);
                yield statement(PreparedStatement.class);
            }
            default -> throw new UnsupportedOperationException(method.toString());
        });
    }

    private DatabaseMetaData metaData() {
        return stub(DatabaseMetaData.class, (proxy, method, args) -> switch (method.getName()) {
            case "supportsGetGeneratedKeys" -> true;
            case "getTables" -> resultSet(tablesExist);
            default -> throw new UnsupportedOperationException(method.toString());
        });
    }

    private <T extends Statement> T statement(Class<T> type) {
        return stub(type, (proxy, method, args) -> switch (method.getName()) {
            case "addBatch", "execute", "executeUpdate" -> {
                String sql = (String) args[0];
                statements.add(sql);
                if (alterFails && sql.equals(ALTER)) {
                    throw new SQLException("ALTER command denied");
                }
                yield switch (method.getName()) {
                    case "execute" -> false;
                    case "executeUpdate" -> 0;
                    default -> null;
                };
            }
            case "executeQuery" -> resultSet(limitedColumn);
            case "executeBatch" -> new int[0];
            case "setString", "clearBatch", "close" -> null;
            default -> throw new UnsupportedOperationException(method.toString());
        });
    }

    private ResultSet resultSet(boolean hasRow) {
        return stub(ResultSet.class, (proxy, method, args) -> switch (method.getName()) {
            case "next" -> hasRow;
            case "getString" -> args[0].equals(1) ? "utf8mb4" : "utf8mb4_unicode_ci";
            case "close" -> null;
            default -> throw new UnsupportedOperationException(method.toString());
        });
    }

    private static <T> T stub(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler));
    }

    private static final class NoOpTaskManager extends TaskManager {

        @Override
        public <T> T sync(Callable<T> function, int timeout) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> Future<T> callMethodSync(Callable<T> method) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PlotSquaredTask taskRepeat(Runnable runnable, TaskTime taskTime) {
            throw new UnsupportedOperationException();
        }

        @Override
        public PlotSquaredTask taskRepeatAsync(Runnable runnable, TaskTime taskTime) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void taskAsync(Runnable runnable) {
        }

        @Override
        public void task(Runnable runnable) {
        }

        @Override
        public void taskLater(Runnable runnable, TaskTime taskTime) {
        }

        @Override
        public void taskLaterAsync(Runnable runnable, TaskTime taskTime) {
        }

    }

}
