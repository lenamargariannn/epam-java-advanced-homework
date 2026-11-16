package com.example.helloworld;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@SpringBootTest
@ExtendWith(OutputCaptureExtension.class)
class HelloWorldApplicationTests {

	@Test
	void printsHelloWorldOnStartup(CapturedOutput output) {
		assertThat(output.getOut()).contains("hello world");
	}

}
