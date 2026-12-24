package com.eventforge.persistence;

import com.eventforge.participant.snapshot.PlayerSnapshot;
import com.eventforge.participant.snapshot.PlayerSnapshotId;

import java.sql.*;
import java.time.Instant;

/**
 * SQLite implementation of SnapshotRepository.
 * <p>
 * All methods are expected to be called from a background executor,
 * never from the main server thread.
 */
public class SQLiteSnapshotRepository implements SnapshotRepository {

    private final DatabaseManager databaseManager;

    public SQLiteSnapshotRepository(DatabaseManager databaseManager) {
        this.databaseManager = databaseManager;
    }

    @Override
    public void saveSnapshot(PlayerSnapshotId snapshotId, PlayerSnapshot snapshot, byte[] payload) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "INSERT OR REPLACE INTO player_snapshots " +
                            "(snapshot_id, session_id, player_uuid, snapshot_version, " +
                            "snapshot_payload, created_at, updated_at, restoration_status) " +
                            "VALUES (?, ?, ?, ?, ?, ?, ?, ?)");

            stmt.setString(1, snapshotId.value().toString());
            stmt.setString(2, snapshot.sessionId().toString());
            stmt.setString(3, snapshot.playerUuid().toString());
            stmt.setInt(4, snapshot.snapshotVersion());
            stmt.setBytes(5, payload);
            stmt.setLong(6, snapshot.capturedAt().toEpochMilli());
            stmt.setLong(7, Instant.now().toEpochMilli());
            stmt.setString(8, snapshot.status().name());

            stmt.executeUpdate();

        } catch (SQLException ex) {
            throw new RuntimeException("Failed to save snapshot: " + ex.getMessage(), ex);
        } finally {
            closeQuietly(stmt);
        }
    }

    @Override
    public byte[] loadSnapshot(PlayerSnapshotId snapshotId) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT snapshot_payload FROM player_snapshots WHERE snapshot_id = ?");

            stmt.setString(1, snapshotId.value().toString());
            rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getBytes("snapshot_payload");
            }
            return null;

        } catch (SQLException ex) {
            throw new RuntimeException("Failed to load snapshot: " + ex.getMessage(), ex);
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    @Override
    public boolean snapshotExists(PlayerSnapshotId snapshotId) {
        Connection conn = null;
        PreparedStatement stmt = null;
        ResultSet rs = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "SELECT COUNT(*) FROM player_snapshots WHERE snapshot_id = ?");

            stmt.setString(1, snapshotId.value().toString());
            rs = stmt.executeQuery();
            if (rs.next()) {
                return rs.getInt(1) > 0;
            }
            return false;

        } catch (SQLException ex) {
            throw new RuntimeException("Failed to check snapshot existence: " + ex.getMessage(), ex);
        } finally {
            closeQuietly(rs);
            closeQuietly(stmt);
        }
    }

    @Override
    public void updateRestorationStatus(PlayerSnapshotId snapshotId, String status) {
        Connection conn = null;
        PreparedStatement stmt = null;
        try {
            conn = databaseManager.getConnection();
            stmt = conn.prepareStatement(
                    "UPDATE player_snapshots SET restoration_status = ?, updated_at = ? " +
                            "WHERE snapshot_id = ?");

            stmt.setString(1, status);
            stmt.setLong(2, Instant.now().toEpochMilli());
            stmt.setString(3, snapshotId.value().toString());
            stmt.executeUpdate();

        } catch (SQLException ex) {
            throw new RuntimeException("Failed to update restoration status: " + ex.getMessage(), ex);
        } finally {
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
}