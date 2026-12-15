package edu.lab18;

import org.springframework.data.jpa.repository.JpaRepository;

interface Matches extends JpaRepository<FinishedMatch,String> {}
