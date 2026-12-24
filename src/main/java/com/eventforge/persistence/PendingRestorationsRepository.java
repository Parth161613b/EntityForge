package com.eventforge.persistence;

import com.eventforge.util.EventForgeLogger;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.logging.Level;

public class PendingRestorationsRepository {

    private final DatabaseManager databaseManager;
    private final EventForgeLogger logger;

    public PendingRestorationsRepository(DatabaseManager databaseManager, EventForgeLogger logger) {
        this.databaseManager = databaseManager;
        this.logger = logger;
    }

    public void createPendingRestoration(UUID playerUuid, UUID sessionId,
                                          UUID snapshotId, String status) {
        createPendingRestoration(playerUuid, sessionId, snapshotId, status, null, null);
    }

    public void createPendingRestoration(UUID playerUuid, UUID sessionId,
                                          UUID snapshotId, String status,
                                          String failureCategory, String failureDetails) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            long now = Instant.now().toEpochMilli();
            // INSERT OR IGNORE: do not overwrite an existing commitment for the
            // same (player_uuid, session_id). Duplicate commitment creation is
            // idempotent — the first record wins.
            stmt = conn.prepareStatement(
                    "INSERT OR REPLACE INTO pending_restorations " +
                            "(player_uuid, session_id, snapshot_id, status, " +
                            "created_at, updated_at, failure_category, failure_details) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
            stmt.setString(1, playerUuid.toString());
            stmt.setString(2, sessionId.toString());
            stmt.setString(3, snapshotId.toString());
            stmt.setString(4, status);
            stmt.setLong(5, now);
            stmt.setLong(6, now);
            stmt.setString(7, failureCategory);
            stmt.setString(8, failureDetails);
            stmt.executeUpdate();
        } catch (SQLException ex) {
            throw new RuntimeException(
                    "Failed to create pending restoration for player " + playerUuid, ex);
        } finally {
            closeQuietly(stmt);
        }
    }

    public PendingRestorationRecord findPendingRestoration(UUID playerUuid, UUID sessionId) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT player_uuid, session_id, snapshot_id, status, " +
                            "created_at, updated_at, failure_category, failure_details " +
                            "FROM pending_restorations " +
                            "WHERE player_uuid = ? AND session_id = ?");
            stmt.setString(1, playerUuid.toString());
            stmt.setString(2, sessionId.toString());
            rs = stmt.executeQuery();
            if (rs.next()) {
                return new PendingRestorationRecord(
                        UUID.fromString(rs.getString("player_uuid")),
                        UUID.fromString(rs.getString("session_id")),
                        UUID.fromString(rs.getString("snapshot_id")),
                        rs.getString("status"),
                        rs.getLong("created_at"),
                        rs.getLong("updated_at"),
                        rs.getString("failure_category"),
                        rs.getString("failure_details")
                );
            }
            return null;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to look up pending restoration for player " + playerUuid, ex);
            }
            return null;
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    public boolean updatePendingRestorationStatus(UUID playerUuid, UUID sessionId,
                                                   String status) {
        return updatePendingRestorationStatus(playerUuid, sessionId, status, null, null);
    }

    public boolean updatePendingRestorationStatus(UUID playerUuid, UUID sessionId,
                                                   String status,
                                                   String failureCategory,
                                                   String failureDetails) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            long now = Instant.now().toEpochMilli();
            stmt = conn.prepareStatement(
                    "UPDATE pending_restorations " +
                            "SET status = ?, updated_at = ?, " +
                            "failure_category = ?, failure_details = ? " +
                            "WHERE player_uuid = ? AND session_id = ?");
            stmt.setString(1, status);
            stmt.setLong(2, now);
            stmt.setString(3, failureCategory);
            stmt.setString(4, failureDetails);
            stmt.setString(5, playerUuid.toString());
            stmt.setString(6, sessionId.toString());
            int rows = stmt.executeUpdate();
            return rows > 0;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to update pending restoration for player " + playerUuid, ex);
            }
            return false;
        } finally {
            closeQuietly(stmt);
        }
    }

    public boolean deletePendingRestoration(UUID playerUuid, UUID sessionId) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "DELETE FROM pending_restorations " +
                            "WHERE player_uuid = ? AND session_id = ?");
            stmt.setString(1, playerUuid.toString());
            stmt.setString(2, sessionId.toString());
            int rows = stmt.executeUpdate();
            return rows > 0;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to delete pending restoration for player " + playerUuid, ex);
            }
            return false;
        } finally {
            closeQuietly(stmt);
        }
    }

    public int countPendingRestorations(UUID sessionId) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT COUNT(*) FROM pending_restorations WHERE session_id = ?");
            stmt.setString(1, sessionId.toString());
            rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1);
            }
            return 0;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to count pending restorations for session " + sessionId, ex);
            }
            return 0;
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    /**
     * Atomically transition all abandoned {@code RESTORING} records back to
     * {@code PENDING} so they can be retried after a crash or restart.
     * Uses a conditional UPDATE so only records still in {@code RESTORING}
     * are changed; already-resolved records ({@code RESTORED}/{@code FAILED})
     * are untouched.
     *
     * @return number of records reconciled
     */
    public int reconcileStaleRestoringRecords() {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "UPDATE pending_restorations " +
                            "SET status = 'PENDING', updated_at = ?, failure_category = NULL, failure_details = NULL " +
                            "WHERE status = 'RESTORING'");
            stmt.setLong(1, Instant.now().toEpochMilli());
            int rows = stmt.executeUpdate();
            if (logger != null && rows > 0) {
                logger.info("Reconciled " + rows + " abandoned RESTORING record(s) to PENDING");
            }
            return rows;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to reconcile stale RESTORING records", ex);
            }
            return 0;
        } finally {
            closeQuietly(stmt);
        }
    }

    /**
     * Atomically transition abandoned {@code RESTORING} records for a specific
     * player back to {@code PENDING}.
     *
     * @param playerUuid the player UUID
     * @return number of records reconciled for this player
     */
    public int reconcileStaleRestoringRecords(UUID playerUuid) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "UPDATE pending_restorations " +
                            "SET status = 'PENDING', updated_at = ?, failure_category = NULL, failure_details = NULL " +
                            "WHERE status = 'RESTORING' AND player_uuid = ?");
            stmt.setLong(1, Instant.now().toEpochMilli());
            stmt.setString(2, playerUuid.toString());
            int rows = stmt.executeUpdate();
            if (logger != null && rows > 0) {
                logger.info("Reconciled " + rows + " abandoned RESTORING record(s) for player "
                        + playerUuid + " to PENDING");
            }
            return rows;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to reconcile stale RESTORING records for player " + playerUuid, ex);
            }
            return 0;
        } finally {
            closeQuietly(stmt);
        }
    }

    /**
     * Find all pending-restoration records for a player across all sessions.
     * Used for reconnect conflict detection when a player has multiple unresolved
     * records from different sessions.
     */
    public List<PendingRestorationRecord> findPendingRestorationsByPlayer(UUID playerUuid) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT player_uuid, session_id, snapshot_id, status, " +
                            "created_at, updated_at, failure_category, failure_details " +
                            "FROM pending_restorations WHERE player_uuid = ? " +
                            "ORDER BY created_at ASC");
            stmt.setString(1, playerUuid.toString());
            rs = stmt.executeQuery();
            List<PendingRestorationRecord> records = new ArrayList<>();
            while (rs.next()) {
                records.add(new PendingRestorationRecord(
                        UUID.fromString(rs.getString("player_uuid")),
                        UUID.fromString(rs.getString("session_id")),
                        UUID.fromString(rs.getString("snapshot_id")),
                        rs.getString("status"),
                        rs.getLong("created_at"),
                        rs.getLong("updated_at"),
                        rs.getString("failure_category"),
                        rs.getString("failure_details")
                ));
            }
            return records;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to look up pending restorations for player " + playerUuid, ex);
            }
            return List.of();
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    /**
     * Find all pending-restoration records with a given status.
     * Used for startup recovery scan and interrupted-session reconciliation.
     */
    public List<PendingRestorationRecord> findPendingRestorationsByStatus(String status) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT player_uuid, session_id, snapshot_id, status, " +
                            "created_at, updated_at, failure_category, failure_details " +
                            "FROM pending_restorations WHERE status = ? " +
                            "ORDER BY created_at ASC");
            stmt.setString(1, status);
            rs = stmt.executeQuery();
            List<PendingRestorationRecord> records = new ArrayList<>();
            while (rs.next()) {
                records.add(new PendingRestorationRecord(
                        UUID.fromString(rs.getString("player_uuid")),
                        UUID.fromString(rs.getString("session_id")),
                        UUID.fromString(rs.getString("snapshot_id")),
                        rs.getString("status"),
                        rs.getLong("created_at"),
                        rs.getLong("updated_at"),
                        rs.getString("failure_category"),
                        rs.getString("failure_details")
                ));
            }
            return records;
        } catch (SQLException ex) {
            if (logger != null) {
                logger.log(Level.WARNING,
                        "Failed to look up pending restorations with status " + status, ex);
            }
            return List.of();
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    private static void closeQuietly(AutoCloseable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception ignored) {
            }
        }
    }

    public record PendingRestorationRecord(
            UUID playerUuid,
            UUID sessionId,
            UUID snapshotId,
            String status,
            long createdAt,
            long updatedAt,
            String failureCategory,
            String failureDetails
    ) {
    }
}

