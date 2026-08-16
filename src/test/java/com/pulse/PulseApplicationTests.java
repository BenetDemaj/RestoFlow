package com.pulse;

import org.junit.jupiter.api.Test;

/**
 * Konteksti ngrihet dhe të gjitha bean-at lidhen.
 *
 * Test i thjeshtë por i vlefshëm: kap gabimet e konfigurimit — një
 * varësi që mungon, një query e pavlefshme te repository, një migrim
 * që s'aplikohet — para se t'i gjesh duke nisur aplikacionin me dorë.
 */
class PulseApplicationTests extends AbstractIntegrationTest {

	@Test
	void contextLoads() {
		// Nëse arrin këtu, i gjithë aplikacioni u ngrit mbi një
		// Postgres të vërtetë me të 13 migrimet e aplikuara.
	}
}