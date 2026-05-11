package com.hotel.dao;

import com.hotel.util.LogUtil;
import java.io.InputStream;
import java.sql.*;
import java.util.Properties;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

/**
 * 数据库连接工具类 - 简易连接池实现
 */
public class DBUtil {
    private static String url;
    private static String username;
    private static String password;
    private static String driver;
    
    private static final int POOL_SIZE = 10;
    private static BlockingQueue<Connection> connectionPool;

    static {
        try {
            Properties props = new Properties();
            InputStream is = DBUtil.class.getClassLoader().getResourceAsStream("db.properties");
            if (is != null) {
                props.load(is);
            }

            String dbHost = getEnvOrDefault("DB_HOST", props.getProperty("db.host", "localhost"));
            String dbPort = getEnvOrDefault("DB_PORT", props.getProperty("db.port", "3306"));
            String dbName = getEnvOrDefault("DB_NAME", props.getProperty("db.name", "hotel_db"));
            String dbUser = getEnvOrDefault("DB_USER", props.getProperty("db.username", "root"));
            String dbPassword = getEnvOrDefault("DB_PASSWORD", props.getProperty("db.password", "root123"));
            driver = props.getProperty("db.driver", "com.mysql.cj.jdbc.Driver");

            url = "jdbc:mysql://" + dbHost + ":" + dbPort + "/" + dbName
                    + "?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai&characterEncoding=utf8";
            username = dbUser;
            password = dbPassword;

            Class.forName(driver);

            connectionPool = new ArrayBlockingQueue<>(POOL_SIZE);
            for (int i = 0; i < POOL_SIZE; i++) {
                connectionPool.offer(createConnection());
            }
            LogUtil.info("数据库连接池初始化完成，连接数: " + POOL_SIZE);
        } catch (Exception e) {
            LogUtil.error("数据库配置加载失败", e);
            throw new RuntimeException("数据库配置加载失败", e);
        }
    }

    private static String getEnvOrDefault(String envKey, String defaultValue) {
        String envValue = System.getenv(envKey);
        return envValue != null && !envValue.isEmpty() ? envValue : defaultValue;
    }
    
    private static Connection createConnection() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    /** 从连接池获取连接 */
    public static Connection getConnection() throws SQLException {
        try {
            Connection conn = connectionPool.poll();
            if (conn == null || conn.isClosed()) {
                conn = createConnection();
            }
            return conn;
        } catch (SQLException e) {
            LogUtil.error("获取数据库连接失败", e);
            throw e;
        }
    }
    
    /** 归还连接到连接池 */
    private static void returnConnection(Connection conn) {
        if (conn != null) {
            try {
                if (!conn.isClosed()) {
                    connectionPool.offer(conn);
                }
            } catch (SQLException e) {
                LogUtil.error("归还连接失败", e);
            }
        }
    }

    /** 关闭资源（使用try-with-resources风格） */
    public static void close(Connection conn, Statement stmt, ResultSet rs) {
        try {
            if (rs != null) rs.close();
        } catch (SQLException e) {
            LogUtil.error("关闭ResultSet失败", e);
        }
        try {
            if (stmt != null) stmt.close();
        } catch (SQLException e) {
            LogUtil.error("关闭Statement失败", e);
        }
        returnConnection(conn);
    }

    /** 关闭资源（无ResultSet） */
    public static void close(Connection conn, Statement stmt) {
        close(conn, stmt, null);
    }
}
