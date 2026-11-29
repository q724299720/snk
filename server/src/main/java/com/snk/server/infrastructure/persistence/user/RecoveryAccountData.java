package com.snk.server.infrastructure.persistence.user;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class RecoveryAccountData {

	private final JdbcTemplate jdbc;

	public RecoveryAccountData(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	public boolean hasData(long userId) {
		// The production database can retain profile columns and foreign keys from older releases.
		// Unknown non-null profile fields count as data, including a previously issued recovery code.
		boolean profile = Boolean.TRUE.equals(jdbc.queryForObject("""
			SELECT jsonb_strip_nulls(to_jsonb(u) - ARRAY['id','auth_provider','status','anonymous_installation_id',
				'created_at','updated_at','last_seen_at','token_version','must_change_password']) <> '{}'::jsonb
				OR COALESCE(to_jsonb(u)->>'token_version','0') <> '0'
				OR COALESCE(to_jsonb(u)->>'must_change_password','false') <> 'false'
			FROM users u WHERE id = ?
			""", Boolean.class, userId));
		if (profile) {
			return true;
		}
		// PostgreSQL quotes schema, table and column identifiers. The account ID stays a bound parameter.
		var checks = jdbc.queryForList("""
			SELECT format('SELECT EXISTS (SELECT 1 FROM %I.%I WHERE %I = ?)', ns.nspname, rel.relname, attr.attname)
			FROM pg_constraint fk JOIN pg_class rel ON rel.oid = fk.conrelid
			JOIN pg_namespace ns ON ns.oid = rel.relnamespace
			JOIN pg_attribute attr ON attr.attrelid = rel.oid AND attr.attnum = ANY(fk.conkey)
			WHERE fk.contype = 'f' AND fk.confrelid = 'users'::regclass
			""", String.class);
		return checks.stream().anyMatch(sql -> Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, userId)));
	}
}
