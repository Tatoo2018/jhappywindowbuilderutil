package com.jhappy.wbutil.test;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.jhappy.wbutil.test.util.TestUtil;


/**
 * XMLファイルへの入力補完をテスト
 * テストのためのリソースはtest-resources/samplefiles2を使用
 */
@DisplayName("UI XML Test: UIperformTest")
class SortTest extends SimpleJDTBuildTest {

	@Test
	public void execTest() throws Exception {
		
		//テスト用のサンプルファイルが保存してあるフォルダ
		final String TEST_RESOURCES_FOLDER = "test-resources";

		TestUtil.doTest(BUNDLE_NAME,project, TEST_RESOURCES_FOLDER, "src/com/test/TestFrame.java");

	}

	

}