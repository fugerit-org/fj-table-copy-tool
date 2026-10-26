package test.org.fugerit.java.tool.copy;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.Properties;

import org.fugerit.java.core.cfg.ConfigRuntimeException;
import org.fugerit.java.core.cli.ArgUtils;
import org.fugerit.java.core.db.connect.ConnectionFactoryImpl;
import org.fugerit.java.tool.copy.CopyTableTool;
import org.junit.Assert;
import org.junit.BeforeClass;
import org.junit.Test;

public class TestCopyTableTool {

	private static final String DRV = "org.hsqldb.jdbcDriver";
	private static final String SOURCE_URL = "jdbc:hsqldb:mem:source_db";
	private static final String TARGET_URL = "jdbc:hsqldb:mem:target_db";
	private static final String USR = "sa";
	private static final String PWD = "";

	@BeforeClass
	public static void initDb() throws Exception {
		Class.forName( DRV );
		try ( Connection sourceConn = DriverManager.getConnection( SOURCE_URL, USR, PWD );
				Statement stmt = sourceConn.createStatement() ) {
			stmt.execute( "CREATE TABLE users_src (id INT PRIMARY KEY, username VARCHAR(64), note VARCHAR(128))" );
			stmt.execute( "INSERT INTO users_src VALUES (1, 'alice', 'admin')" );
			stmt.execute( "INSERT INTO users_src VALUES (2, 'bob', NULL)" );
			stmt.execute( "INSERT INTO users_src VALUES (3, 'charlie', 'guest')" );
		}
		try ( Connection targetConn = DriverManager.getConnection( TARGET_URL, USR, PWD );
				Statement stmt = targetConn.createStatement() ) {
			stmt.execute( "CREATE TABLE users_dst (id INT PRIMARY KEY, username VARCHAR(64), note VARCHAR(128))" );
			stmt.execute( "CREATE TABLE users_filtered_dst (id INT PRIMARY KEY, username VARCHAR(64), note VARCHAR(128))" );
		}
	}

	private String[] buildArgs( String sourceTable, String targetTable, String where ) {
		if ( where == null ) {
			return new String[] {
				ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE ), ConnectionFactoryImpl.PROP_CF_MODE_DC,
				ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_DRV ), DRV,
				ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_URL ), SOURCE_URL,
				ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_USR ), USR,
				ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_PWD ), PWD,
				ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE ), ConnectionFactoryImpl.PROP_CF_MODE_DC,
				ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_DRV ), DRV,
				ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_URL ), TARGET_URL,
				ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_USR ), USR,
				ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_PWD ), PWD,
				ArgUtils.getArgString( CopyTableTool.ARG_SOURCE_TABLE ), sourceTable,
				ArgUtils.getArgString( CopyTableTool.ARG_TARGET_TABLE ), targetTable
			};
		}
		return new String[] {
			ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE ), ConnectionFactoryImpl.PROP_CF_MODE_DC,
			ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_DRV ), DRV,
			ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_URL ), SOURCE_URL,
			ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_USR ), USR,
			ArgUtils.getArgString( CopyTableTool.PREFIX_SOURCE + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_PWD ), PWD,
			ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE ), ConnectionFactoryImpl.PROP_CF_MODE_DC,
			ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_DRV ), DRV,
			ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_URL ), TARGET_URL,
			ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_USR ), USR,
			ArgUtils.getArgString( CopyTableTool.PREFIX_TARGET + "-" + ConnectionFactoryImpl.PROP_CF_MODE_DC_PWD ), PWD,
			ArgUtils.getArgString( CopyTableTool.ARG_SOURCE_TABLE ), sourceTable,
			ArgUtils.getArgString( CopyTableTool.ARG_TARGET_TABLE ), targetTable,
			ArgUtils.getArgString( CopyTableTool.ARG_WHERE ), where
		};
	}

	@Test
	public void testCopyAllRowsViaMain() throws Exception {
		String[] args = this.buildArgs( "users_src", "users_dst", null );
		CopyTableTool.main( args );
		try ( Connection targetConn = DriverManager.getConnection( TARGET_URL, USR, PWD );
				Statement stmt = targetConn.createStatement();
				ResultSet rs = stmt.executeQuery( "SELECT COUNT(*) FROM users_dst" ) ) {
			Assert.assertTrue( rs.next() );
			Assert.assertEquals( 3, rs.getInt( 1 ) );
		}
	}

	@Test
	public void testCopyFilteredRows() throws Exception {
		String[] args = this.buildArgs( "users_src", "users_filtered_dst", "id >= 2" );
		Properties params = ArgUtils.getArgs( args );
		int copied = CopyTableTool.handle( params );
		Assert.assertEquals( 2, copied );
		try ( Connection targetConn = DriverManager.getConnection( TARGET_URL, USR, PWD );
				Statement stmt = targetConn.createStatement();
				ResultSet rs = stmt.executeQuery( "SELECT id, username, note FROM users_filtered_dst ORDER BY id" ) ) {
			Assert.assertTrue( rs.next() );
			Assert.assertEquals( 2, rs.getInt( "id" ) );
			Assert.assertEquals( "bob", rs.getString( "username" ) );
			Assert.assertNull( rs.getString( "note" ) );
			Assert.assertTrue( rs.next() );
			Assert.assertEquals( 3, rs.getInt( "id" ) );
			Assert.assertEquals( "charlie", rs.getString( "username" ) );
			Assert.assertEquals( "guest", rs.getString( "note" ) );
			Assert.assertFalse( rs.next() );
		}
	}

	@Test
	public void testMissingParams() {
		Properties emptyParams = new Properties();
		Assert.assertThrows( ConfigRuntimeException.class, () -> CopyTableTool.handle( emptyParams ) );
		CopyTableTool.main( new String[] {} );
	}

}
