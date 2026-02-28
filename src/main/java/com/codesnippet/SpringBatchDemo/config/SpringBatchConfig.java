package com.codesnippet.SpringBatchDemo.config;

import com.codesnippet.SpringBatchDemo.entity.Person;
import com.codesnippet.SpringBatchDemo.repository.PersonRepository;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;

import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.data.RepositoryItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.LineMapper;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.batch.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import org.springframework.transaction.PlatformTransactionManager;


@Configuration
public class SpringBatchConfig {

	@Autowired
	private PersonRepository personRepository;


	@Bean
	public FlatFileItemReader<Person> reader() {
		return new FlatFileItemReaderBuilder<Person>()   //	WHY FlatFileItemReader? Because input is: CSV File It reads file line by line.

				.name("personItemReader")
				.resource(new ClassPathResource("people-1000.csv"))
				.linesToSkip(1)
				.lineMapper(lineMapper())
				.targetType(Person.class)
				.build();
	}
	private LineMapper<Person> lineMapper() {         //LineMapper This converts: CSV LINE → Java Object
		DefaultLineMapper<Person> lineMapper = new DefaultLineMapper<>();

		DelimitedLineTokenizer lineTokenizer = new DelimitedLineTokenizer(); //DelimitedLineTokenizer Delimiter = ,Means Split CSV by comma
		lineTokenizer.setDelimiter(",");
		lineTokenizer.setStrict(false);
		lineTokenizer.setNames("id", "userId", "firstName", "lastName", "gender", "email", "phone", "dateOfBirth", "jobTitle");
        // setNames() --Mapping: CSV Column → Entity Field Example: CSV: Shelia, Mapped to: firstName

		//BeanWrapperFieldSetMapper ---Automatically maps: CSV → Person object : Using setter methods
		BeanWrapperFieldSetMapper<Person> fieldSetMapper = new BeanWrapperFieldSetMapper<>();
		fieldSetMapper.setTargetType(Person.class);

		lineMapper.setLineTokenizer(lineTokenizer);
		lineMapper.setFieldSetMapper(fieldSetMapper);

		return lineMapper;
	}

	@Bean
	PersonProcessor processor() {               //Spring creates object and injects into Step
		return new PersonProcessor();
	}


	//WHY RepositoryItemWriter?
	//Instead of JDBC: You directly use: JPA Repository.
	@Bean
	RepositoryItemWriter<Person> writer() {
		RepositoryItemWriter<Person> writer = new RepositoryItemWriter<>();
		writer.setRepository(personRepository);
		writer.setMethodName("save"); //Means: For each Person: personRepository.save(person ) ,is called internally.
		return writer;
	}


	//What is Job?Job = Entire batch process ,
	//Example: Import CSV job, Job Contains: Steps
	@Bean
	public Job job(JobRepository jobRepository, Step step) {
		return new JobBuilder("importPersons", jobRepository)
				.start(step)
				.build();
	}


	//Why TransactionManager in chunk()
	//Your code: - chunk(10, transactionManager)  : -This means: -One database transaction per chunk.,
	//,If error happens: -Rollback only current chunk, Not whole job
	@Bean
	public Step step(JobRepository jobRepository, PlatformTransactionManager transactionManager) {
		return new StepBuilder("csv-import-step", jobRepository)
				.<Person, Person>chunk(10, transactionManager)    //The chunk() method comes from:-StepBuilder class
				.reader(reader())
				.processor(processor())
				.writer(writer())
				.build();
	}

}
