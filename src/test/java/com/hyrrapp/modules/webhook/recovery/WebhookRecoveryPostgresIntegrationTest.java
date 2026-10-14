package com.hyrrapp.modules.webhook.recovery;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import java.sql.*;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.jupiter.api.Assertions.*;

/** Opt-in PostgreSQL tests for row-lock serialization, uniqueness, and atomic recovery writes. */
class WebhookRecoveryPostgresIntegrationTest {
    @Test void concurrentReplayIsAcceptedOnceAndRollbackLeavesNoPartialRecoveryState() throws Exception {
        String url=System.getenv("WEBHOOK_PG_TEST_URL"), user=System.getenv("WEBHOOK_PG_TEST_USER"), password=System.getenv("WEBHOOK_PG_TEST_PASSWORD");
        Assumptions.assumeTrue(url!=null&&user!=null&&password!=null,"Set WEBHOOK_PG_TEST_URL, WEBHOOK_PG_TEST_USER, and WEBHOOK_PG_TEST_PASSWORD for PostgreSQL recovery tests");
        String suffix=UUID.randomUUID().toString().replace('-','_'), delivery="wr_delivery_"+suffix, dead="wr_dead_"+suffix, audit="wr_audit_"+suffix;
        try(Connection c=DriverManager.getConnection(url,user,password); Statement s=c.createStatement()){
            s.execute("CREATE TABLE "+delivery+" (delivery_id TEXT PRIMARY KEY,status TEXT NOT NULL,claim_token TEXT,replay_count INT NOT NULL DEFAULT 0)");
            s.execute("CREATE TABLE "+dead+" (delivery_id TEXT UNIQUE REFERENCES "+delivery+"(delivery_id),replay_count INT NOT NULL DEFAULT 0)");
            s.execute("CREATE TABLE "+audit+" (id BIGSERIAL PRIMARY KEY,delivery_id TEXT NOT NULL,action TEXT NOT NULL)");
            s.execute("INSERT INTO "+delivery+" VALUES ('d-1','DEAD_LETTERED',NULL,0)"); s.execute("INSERT INTO "+dead+" VALUES ('d-1',0)");
        }
        try {
            rollbackRecovery(url,user,password,delivery,dead,audit);
            assertEquals("DEAD_LETTERED",status(url,user,password,delivery)); assertEquals(1,count(url,user,password,dead)); assertEquals(0,count(url,user,password,audit));
            CountDownLatch locked=new CountDownLatch(1), competingRequest=new CountDownLatch(1), release=new CountDownLatch(1); ExecutorService pool=Executors.newFixedThreadPool(2);
            try {
                Future<Boolean> first=pool.submit(()->replay(url,user,password,delivery,dead,audit,true,locked,competingRequest,release));
                Future<Boolean> second=pool.submit(()->replay(url,user,password,delivery,dead,audit,false,locked,competingRequest,release));
                assertTrue(competingRequest.await(5,TimeUnit.SECONDS)); release.countDown();
                assertTrue(first.get(10,TimeUnit.SECONDS)); assertFalse(second.get(10,TimeUnit.SECONDS));
            } finally { release.countDown(); pool.shutdownNow(); }
            assertEquals("PENDING",status(url,user,password,delivery)); assertEquals(1,count(url,user,password,dead)); assertEquals(1,count(url,user,password,audit));
            assertThrows(SQLException.class,()->insertDuplicate(url,user,password,dead));
        } finally {
            try(Connection c=DriverManager.getConnection(url,user,password); Statement s=c.createStatement()){s.execute("DROP TABLE IF EXISTS "+audit);s.execute("DROP TABLE IF EXISTS "+dead);s.execute("DROP TABLE IF EXISTS "+delivery);}
        }
    }

    private boolean replay(String url,String user,String password,String delivery,String dead,String audit,boolean hold,CountDownLatch locked,CountDownLatch competing,CountDownLatch release)throws Exception{
        try(Connection c=DriverManager.getConnection(url,user,password)){
            c.setAutoCommit(false); if(hold){try(PreparedStatement p=c.prepareStatement("SELECT status FROM "+delivery+" WHERE delivery_id='d-1' FOR UPDATE")){p.executeQuery().close();} locked.countDown(); if(!competing.await(5,TimeUnit.SECONDS))throw new AssertionError("Second replay did not start"); release.await(5,TimeUnit.SECONDS);}
            else {if(!locked.await(5,TimeUnit.SECONDS))throw new AssertionError("First replay did not lock delivery"); competing.countDown();}
            String state; try(PreparedStatement p=c.prepareStatement("SELECT status FROM "+delivery+" WHERE delivery_id='d-1' FOR UPDATE");ResultSet r=p.executeQuery()){r.next();state=r.getString(1);}
            if(!"DEAD_LETTERED".equals(state)){c.commit();return false;}
            try(Statement s=c.createStatement()){s.executeUpdate("UPDATE "+delivery+" SET status='PENDING',replay_count=replay_count+1 WHERE delivery_id='d-1'");s.executeUpdate("UPDATE "+dead+" SET replay_count=replay_count+1 WHERE delivery_id='d-1'");s.executeUpdate("INSERT INTO "+audit+"(delivery_id,action) VALUES ('d-1','MANUAL_REPLAY_ACCEPTED')");}
            c.commit(); return true;
        }
    }
    private void rollbackRecovery(String url,String user,String password,String delivery,String dead,String audit)throws Exception{try(Connection c=DriverManager.getConnection(url,user,password)){c.setAutoCommit(false);try(Statement s=c.createStatement()){s.executeUpdate("UPDATE "+delivery+" SET status='PENDING' WHERE delivery_id='d-1'");s.executeUpdate("UPDATE "+dead+" SET replay_count=replay_count+1 WHERE delivery_id='d-1'");s.executeUpdate("INSERT INTO "+audit+"(delivery_id,action) VALUES ('d-1','MANUAL_REPLAY_ACCEPTED')");}c.rollback();}}
    private String status(String url,String user,String password,String table)throws Exception{try(Connection c=DriverManager.getConnection(url,user,password);Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT status FROM "+table+" WHERE delivery_id='d-1'")){r.next();return r.getString(1);}}
    private int count(String url,String user,String password,String table)throws Exception{try(Connection c=DriverManager.getConnection(url,user,password);Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT count(*) FROM "+table)){r.next();return r.getInt(1);}}
    private void insertDuplicate(String url,String user,String password,String table)throws Exception{try(Connection c=DriverManager.getConnection(url,user,password);Statement s=c.createStatement()){s.executeUpdate("INSERT INTO "+table+" VALUES ('d-1',0)");}}
}
