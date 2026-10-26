package org.fugerit.java.tool.copy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

import org.fugerit.java.core.cli.ArgUtils;
import org.fugerit.java.core.db.connect.ConnectionFactoryCloseable;
import org.fugerit.java.core.db.connect.ConnectionFactoryImpl;
import org.fugerit.java.core.db.dao.DAOException;
import org.fugerit.java.core.lang.helpers.StringUtils;
import org.fugerit.java.tool.util.ArgHelper;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CopyTableTool {

	private CopyTableTool() {}

	public static final String PREFIX_SOURCE = "source";

	public static final String PREFIX_TARGET = "target";

	public static final String ARG_SOURCE_TABLE = "source-table";

	public static final String ARG_TARGET_TABLE = "target-table";

	public static final String ARG_WHERE = "where";

	private static String buildSelectSql( String sourceTable, String where ) {
		StringBuilder sql = new StringBuilder( "SELECT * FROM " ).append( sourceTable );
		if ( StringUtils.isNotEmpty( where ) ) {
			sql.append( " WHERE " ).append( where );
		}
		return sql.toString();
	}

	private static String buildInsertSql( String targetTable, List<String> columns ) {
		String colNames = StringUtils.concat( ", ", columns );
		String placeholders = StringUtils.concat( ", ", Collections.nCopies( columns.size(), "?" ) );
		return "INSERT INTO " + targetTable + " (" + colNames + ") VALUES (" + placeholders + ")";
	}

	public static int copyTable( Connection sourceConn, Connection targetConn, String sourceTable, String targetTable, String where ) throws SQLException {
		int copiedRows = 0;
		String selectSql = buildSelectSql( sourceTable, where );
		log.info( "Executing source query : {}", selectSql );
		try ( Statement stmt = sourceConn.createStatement();
				ResultSet rs = stmt.executeQuery( selectSql ) ) {
			ResultSetMetaData metaData = rs.getMetaData();
			int columnCount = metaData.getColumnCount();
			List<String> columns = new ArrayList<>( columnCount );
			for ( int i = 1; i <= columnCount; i++ ) {
				columns.add( metaData.getColumnName( i ) );
			}
			String insertSql = buildInsertSql( targetTable, columns );
			log.info( "Executing target insert : {}", insertSql );
			try ( PreparedStatement insertPs = targetConn.prepareStatement( insertSql ) ) {
				while ( rs.next() ) {
					for ( int i = 1; i <= columnCount; i++ ) {
						Object value = rs.getObject( i );
						if ( value == null ) {
							insertPs.setNull( i, metaData.getColumnType( i ) );
						} else {
							insertPs.setObject( i, value );
						}
					}
					copiedRows += insertPs.executeUpdate();
				}
			}
		}
		log.info( "Copied {} rows from {} to {}", copiedRows, sourceTable, targetTable );
		return copiedRows;
	}

	public static int handle( Properties params ) throws DAOException {
		ArgHelper.checkAllRequiredThrowRuntimeEx( params, ARG_SOURCE_TABLE, ARG_TARGET_TABLE );
		return DAOException.get( () -> {
			String sourceTable = params.getProperty( ARG_SOURCE_TABLE );
			String targetTable = params.getProperty( ARG_TARGET_TABLE );
			String where = params.getProperty( ARG_WHERE );
			log.info( "Starting table copy : {} -> {} (where: {})", sourceTable, targetTable, where );
			try ( ConnectionFactoryCloseable sourceCf = ConnectionFactoryImpl.wrap( ConnectionFactoryImpl.newInstance( params, PREFIX_SOURCE, null ) );
					ConnectionFactoryCloseable targetCf = ConnectionFactoryImpl.wrap( ConnectionFactoryImpl.newInstance( params, PREFIX_TARGET, null ) );
					Connection sourceConn = sourceCf.getConnection();
					Connection targetConn = targetCf.getConnection() ) {
				return copyTable( sourceConn, targetConn, sourceTable, targetTable, where );
			}
		} );
	}

	public static void main( String[] args ) {
		try {
			Properties params = ArgUtils.getArgs( args );
			handle( params );
		} catch ( Exception e ) {
			log.error( "Error copying table : " + e.getMessage(), e );
		}
	}

}
