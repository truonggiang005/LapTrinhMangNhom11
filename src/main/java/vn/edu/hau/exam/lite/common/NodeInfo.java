package vn.edu.hau.exam.lite.common;

/** Thông tin 1 server trong cụm (đọc từ application.properties). */
public record NodeInfo(int index, String id, String host, int port, String dbName) { }
